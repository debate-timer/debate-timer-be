package com.debatetimer.service.sharing;

import com.debatetimer.domain.sharing.TimerEventData;
import com.debatetimer.domain.sharing.TimerEventType;
import jakarta.annotation.Nullable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

@Component
public class SharingRoomRegistry {

    // 종료·중단 직후 입장한 청중에게만 알린다. 이후 같은 룸을 다시 공유할 때 먼저 입장한 청중은 대기 화면을 보게 한다.
    static final Duration FINISHED_TTL = Duration.ofMinutes(5);
    static final Duration VERSION_TTL = Duration.ofDays(1);
    static final Duration SYNC_REQUEST_TTL = Duration.ofDays(1);
    static final Duration SYNC_REQUEST_INTERVAL = Duration.ofMillis(500);
    // 사회자의 상태 공유(5초 간격) 두 번이 지나도록 새 상태가 없으면, 흐른 시간을 짐작해 보여주지 않는다
    static final Duration SNAPSHOT_MAX_AGE = Duration.ofSeconds(10);
    private static final int ROOM_LOCK_STRIPES = 64;

    private final Map<Long, EndedRoom> endedRooms = new ConcurrentHashMap<>();
    private final Map<Long, AcceptedVersion> lastAcceptedVersions = new ConcurrentHashMap<>();
    private final Map<Long, Instant> lastSyncRequestedAt = new ConcurrentHashMap<>();
    private final Map<Long, SyncSnapshot> lastSnapshots = new ConcurrentHashMap<>();
    private final Object[] roomLocks = createRoomLocks();
    private final Clock clock;

    public SharingRoomRegistry() {
        this(Clock.systemDefaultZone());
    }

    SharingRoomRegistry(Clock clock) {
        this.clock = clock;
    }

    public void markFinished(long roomId) {
        markEnded(roomId, TimerEventType.FINISHED);
    }

    public void markAborted(long roomId) {
        markEnded(roomId, TimerEventType.ABORT);
    }

    public void reopen(long roomId) {
        endedRooms.remove(roomId);
    }

    public boolean isFinished(long roomId) {
        return findEndEvent(roomId).filter(TimerEventType.FINISHED::equals).isPresent();
    }

    public boolean isAborted(long roomId) {
        return findEndEvent(roomId).filter(TimerEventType.ABORT::equals).isPresent();
    }

    /**
     * 종료 유지 시간 안의 룸이면 정상 종료(FINISHED)인지 중도 중단(ABORT)인지 알려준다.
     */
    public Optional<TimerEventType> findEndEvent(long roomId) {
        EndedRoom endedRoom = endedRooms.get(roomId);
        if (endedRoom == null) {
            return Optional.empty();
        }
        if (isExpired(endedRoom.expiration())) {
            endedRooms.remove(roomId, endedRoom);
            return Optional.empty();
        }
        return Optional.of(endedRoom.endEvent());
    }

    /**
     * 룸에서 마지막으로 수락한 버전보다 큰 버전만 수락한다.
     * 같거나 작은 버전은 재전송으로 인한 중복이거나 순서가 뒤바뀐 오래된 이벤트로 본다.
     * 버전이 없는 이벤트는 하위 호환을 위해 항상 수락하며, 마지막 버전을 바꾸지 않는다.
     */
    public boolean acceptVersion(long roomId, @Nullable Long version) {
        if (version == null) {
            return true;
        }

        AtomicBoolean accepted = new AtomicBoolean(false);
        lastAcceptedVersions.compute(roomId, (id, lastAccepted) -> {
            if (lastAccepted != null && version <= lastAccepted.version()) {
                return lastAccepted;
            }
            accepted.set(true);
            return new AcceptedVersion(version, clock.instant());
        });
        return accepted.get();
    }

    /**
     * 사회자가 새로 공유를 시작하면 다른 기기(시계)에서 발행할 수 있으므로 버전 기준을 초기화한다.
     */
    public void resetVersion(long roomId) {
        runExclusively(roomId, () -> lastAcceptedVersions.remove(roomId));
    }

    /**
     * 룸별로 사회자에게 보내는 상태 공유 요청의 최소 간격을 강제한다.
     * 여러 청중이 동시에 입장하거나 재구독하면 요청이 그만큼 늘어나고, 사회자의 응답은 룸 전체로 중계되므로
     * 메시지가 크게 증폭된다. 짧은 간격의 뒤따르는 요청은 직전 요청의 응답이 대신하므로 버린다.
     *
     * @return 요청을 보내도 되면 true
     */
    public boolean tryAcquireSyncRequest(long roomId) {
        Instant now = clock.instant();
        AtomicBoolean acquired = new AtomicBoolean(false);
        lastSyncRequestedAt.compute(roomId, (id, lastRequested) -> {
            if (lastRequested != null && now.isBefore(lastRequested.plus(SYNC_REQUEST_INTERVAL))) {
                return lastRequested;
            }
            acquired.set(true);
            return now;
        });
        return acquired.get();
    }

    /**
     * 룸의 상태 공유 요청 간격 기준을 지운다. 다음 요청은 간격과 무관하게 허용된다.
     */
    public void resetSyncRequest(long roomId) {
        lastSyncRequestedAt.remove(roomId);
    }

    /**
     * 룸에 마지막으로 중계한 현재 상태(SYNC)를 중계한 시각과 함께 보관한다.
     * 새 청중이 사회자의 응답을 기다리지 않고 바로 화면을 띄울 수 있게 한다.
     * 중계 응답에 담은 서버 시각과 같은 시각을 받아, 이후 흐른 시간을 같은 기준으로 계산한다.
     */
    public void saveSnapshot(long roomId, @Nullable Long version, TimerEventData data, Instant relayedAt) {
        lastSnapshots.put(roomId, new SyncSnapshot(data, version, relayedAt));
    }

    /**
     * 보관 유지 시간 안의 마지막 현재 상태를 알려준다.
     */
    public Optional<SyncSnapshot> findSnapshot(long roomId) {
        SyncSnapshot snapshot = lastSnapshots.get(roomId);
        if (snapshot == null) {
            return Optional.empty();
        }
        if (isExpired(snapshot.relayedAt().plus(SNAPSHOT_MAX_AGE))) {
            lastSnapshots.remove(roomId, snapshot);
            return Optional.empty();
        }
        return Optional.of(snapshot);
    }

    /**
     * 보관한 현재 상태가 더는 맞지 않을 때(상태가 바뀐 이벤트, 새 사회자) 지운다.
     */
    public void clearSnapshot(long roomId) {
        lastSnapshots.remove(roomId);
    }

    /**
     * 같은 룸의 작업(버전 수락·룸 상태 변경·중계, 버전 초기화)을 하나씩 실행한다.
     * 인바운드 메시지는 여러 스레드에서 동시에 처리될 수 있어, 낮은 버전의 상태 변경이나 중계가
     * 높은 버전보다 늦게 반영되는 것을 막는다. 룸 수만큼 락이 늘지 않도록 고정 개수의 락을 나눠 쓴다.
     */
    public void runExclusively(long roomId, Runnable action) {
        synchronized (roomLocks[Math.floorMod(Long.hashCode(roomId), ROOM_LOCK_STRIPES)]) {
            action.run();
        }
    }

    public void removeExpired() {
        endedRooms.values().removeIf(endedRoom -> isExpired(endedRoom.expiration()));
        lastAcceptedVersions.values()
                .removeIf(accepted -> isExpired(accepted.acceptedAt().plus(VERSION_TTL)));
        lastSyncRequestedAt.values()
                .removeIf(requestedAt -> isExpired(requestedAt.plus(SYNC_REQUEST_TTL)));
        lastSnapshots.values()
                .removeIf(snapshot -> isExpired(snapshot.relayedAt().plus(SNAPSHOT_MAX_AGE)));
    }

    private void markEnded(long roomId, TimerEventType endEvent) {
        endedRooms.put(roomId, new EndedRoom(endEvent, clock.instant().plus(FINISHED_TTL)));
    }

    private boolean isExpired(Instant expiration) {
        return !clock.instant().isBefore(expiration);
    }

    private static Object[] createRoomLocks() {
        Object[] locks = new Object[ROOM_LOCK_STRIPES];
        for (int i = 0; i < ROOM_LOCK_STRIPES; i++) {
            locks[i] = new Object();
        }
        return locks;
    }

    private record AcceptedVersion(long version, Instant acceptedAt) {
    }

    public record SyncSnapshot(TimerEventData data, @Nullable Long version, Instant relayedAt) {
    }

    private record EndedRoom(TimerEventType endEvent, Instant expiration) {
    }
}
