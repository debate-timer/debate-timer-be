package com.debatetimer.service.sharing;

import com.debatetimer.config.sharing.SubscriptionMessageSender;
import com.debatetimer.domain.sharing.TimerEvent;
import com.debatetimer.domain.sharing.TimerEventType;
import com.debatetimer.dto.sharing.request.ChairmanSharingRequest;
import com.debatetimer.dto.sharing.request.RecordingJoinRequest;
import com.debatetimer.dto.sharing.request.SharingRequest;
import com.debatetimer.dto.sharing.response.RecordingJoinResponse;
import com.debatetimer.dto.sharing.response.SharingResponse;
import com.debatetimer.dto.sharing.response.TimerEventDataResponse;
import com.debatetimer.service.sharing.SharingRoomRegistry.SyncSnapshot;
import jakarta.annotation.Nullable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class SharingService {

    private static final String ROOM_CHANNEL_PREFIX = "/room/";
    private static final String CHAIRMAN_CHANNEL_PREFIX = "/chairman/";

    private final SharingRoomRegistry sharingRoomRegistry;
    private final ChairmanSessionRegistry chairmanSessionRegistry;
    private final SharingLogService sharingLogService;
    private final SimpMessageSendingOperations messagingTemplate;
    private final SubscriptionMessageSender subscriptionMessageSender;
    private final Clock clock;

    @Autowired
    public SharingService(
            SharingRoomRegistry sharingRoomRegistry,
            ChairmanSessionRegistry chairmanSessionRegistry,
            SharingLogService sharingLogService,
            SimpMessageSendingOperations messagingTemplate,
            SubscriptionMessageSender subscriptionMessageSender
    ) {
        this(sharingRoomRegistry, chairmanSessionRegistry, sharingLogService, messagingTemplate,
                subscriptionMessageSender, Clock.systemUTC());
    }

    SharingService(
            SharingRoomRegistry sharingRoomRegistry,
            ChairmanSessionRegistry chairmanSessionRegistry,
            SharingLogService sharingLogService,
            SimpMessageSendingOperations messagingTemplate,
            SubscriptionMessageSender subscriptionMessageSender,
            Clock clock
    ) {
        this.sharingRoomRegistry = sharingRoomRegistry;
        this.chairmanSessionRegistry = chairmanSessionRegistry;
        this.sharingLogService = sharingLogService;
        this.messagingTemplate = messagingTemplate;
        this.subscriptionMessageSender = subscriptionMessageSender;
        this.clock = clock;
    }

    /**
     * 사회자 이벤트를 룸 채널로 중계한다.
     * - 룸의 활성 사회자 세션이 보낸 이벤트만 중계한다. 활성 사회자는 권한을 확인한 사회자 채널 구독으로만 정해지며,
     *   그 외 세션의 이벤트는 버리고 현재 활성 사회자를 다시 알린다.
     * - 이미 공유한 버전 이하의 이벤트(중복·순서가 뒤바뀐 이벤트)는 중계하지 않고 룸 상태도 바꾸지 않는다.
     * - 버전 수락부터 중계까지 룸 단위로 하나씩 실행해, 낮은 버전이 높은 버전보다 늦게 반영되지 않게 한다.
     * - 청중이 수신 시점까지 흐른 시간을 보정할 수 있도록, 서버가 이벤트를 중계한 시각(epoch ms)을 함께 담는다.
     * - 녹음 참여 이벤트는 사회자가 보낸 다기기 녹음 참가 정보를 함께 담아 중계한다.
     * - 중단된 룸은 사회자가 다시 공유를 시작하기 전까지 어떤 이벤트도 중계하지 않아, 늦게 도착한 이벤트가 공유를 되살리지 않게 한다.
     * - 이미 정상 종료된 룸에 늦게 도착한 중단은 종료 사유를 바꾸지 않도록 버린다.
     * - 중계한 현재 상태(SYNC)는 새 청중에게 바로 보여줄 수 있도록 보관한다. 타이머 상태를 바꾸는 이벤트는 중계하기 전에
     *   보관한 상태를 지워, 중계에 실패해도 바뀌기 전 상태가 새 청중에게 가지 않게 한다.
     */
    public void share(long roomId, String chairmanSessionId, SharingRequest request) {
        TimerEvent timerEvent = request.toTimerEvent();
        sharingRoomRegistry.runExclusively(roomId, () -> {
            if (!chairmanSessionRegistry.isActive(roomId, chairmanSessionId)) {
                logRecordingEvent(roomId, request, "not active chairman");
                notifyActiveChairman(roomId);
                return;
            }
            if (sharingRoomRegistry.isAborted(roomId)) {
                logRecordingEvent(roomId, request, "aborted room");
                return;
            }
            if (timerEvent.getEventType() == TimerEventType.ABORT && sharingRoomRegistry.isFinished(roomId)) {
                return;
            }
            if (!sharingRoomRegistry.acceptVersion(roomId, request.version())) {
                logRecordingEvent(roomId, request, "stale version");
                return;
            }

            updateRoomStatus(roomId, timerEvent.getEventType());
            if (timerEvent.getEventType().changesTimerState()) {
                sharingRoomRegistry.clearSnapshot(roomId);
            }
            Instant relayedAt = clock.instant();
            messagingTemplate.convertAndSend(ROOM_CHANNEL_PREFIX + roomId,
                    createResponse(request, timerEvent, relayedAt));
            if (timerEvent.getEventType().isSync()) {
                sharingRoomRegistry.saveSnapshot(roomId, request.version(), timerEvent.getTimerEventData(), relayedAt);
            }
            logRecordingEvent(roomId, request, "relayed");
            recordSharingLog(roomId, timerEvent);
        });
    }

    // 웹소켓 이벤트는 요청 로그에 남지 않으므로, 다기기 녹음 참가 정보가 청중에게 갔는지 추적할 수 있게 남긴다. 참가 코드는 남기지 않는다.
    private void logRecordingEvent(long roomId, SharingRequest request, String result) {
        if (!request.eventType().requiresRecording()) {
            return;
        }
        String sessionKey = Optional.ofNullable(request.recording())
                .map(RecordingJoinRequest::sessionKey)
                .orElse(null);
        log.info("Recording sharing event {}: roomId={}, eventType={}, version={}, sessionKey={}",
                result, roomId, request.eventType(), request.version(), sessionKey);
    }

    /**
     * 사회자의 구독은 공유 시작을 뜻하므로, 최신 사회자로 등록하고 이전에 종료된 룸이라도 다시 진행 상태로 되돌린다.
     * 새 사회자는 직전 공유 요청의 응답을 보낸 적이 없으므로, 상태 공유 요청 간격 기준도 함께 지운다.
     */
    public void startChairman(long roomId, String chairmanSessionId, String simpSessionId) {
        sharingRoomRegistry.runExclusively(roomId, () -> {
            if (claimChairman(roomId, chairmanSessionId, simpSessionId).isAccepted()) {
                sharingRoomRegistry.reopen(roomId);
                sharingRoomRegistry.resetSyncRequest(roomId);
                runSharingLog(() -> sharingLogService.start(roomId));
            }
        });
    }

    /**
     * 새 청중에게 보여줄 상태를 준비한다.
     * - 종료·중단된 룸이면 청중에게 종료(FINISHED)·중단(ABORT)을 알린다.
     * - 활성 사회자가 없으면 청중에게 사회자 부재를 알린다.
     * - 그 외에는 보관한 마지막 현재 상태가 있으면 보관 뒤 흐른 시간을 반영해 새 청중의 구독에만 바로 보내고,
     *   사회자에게 현재 상태 공유를 요청한다. 보관한 상태는 원래 버전을 담으므로, 사회자의 응답이 먼저 도착하면 청중이 무시한다.
     *   보관한 상태를 보내지 못해도 사회자에게 요청은 보낸다.
     * 사회자의 응답은 룸 전체로 중계되므로, 짧은 간격의 뒤따르는 요청은 직전 요청의 응답이 대신한다.
     * 그래서 룸별 최소 간격 안의 요청은 보내지 않는다.
     */
    public void joinAudience(long roomId, @Nullable String sessionId, @Nullable String subscriptionId) {
        Optional<TimerEventType> endEvent = sharingRoomRegistry.findEndEvent(roomId);
        if (endEvent.isPresent()) {
            messagingTemplate.convertAndSend(ROOM_CHANNEL_PREFIX + roomId, new SharingResponse(endEvent.get()));
            return;
        }
        runSharingLog(() -> sharingLogService.joinAudience(roomId));
        if (!chairmanSessionRegistry.hasActiveChairman(roomId)) {
            messagingTemplate.convertAndSend(ROOM_CHANNEL_PREFIX + roomId,
                    new SharingResponse(TimerEventType.CHAIRMAN_ABSENT));
            return;
        }
        sendSnapshot(roomId, sessionId, subscriptionId);
        if (!sharingRoomRegistry.tryAcquireSyncRequest(roomId)) {
            return;
        }
        messagingTemplate.convertAndSend(CHAIRMAN_CHANNEL_PREFIX + roomId, ChairmanSharingRequest.syncRequest(roomId));
    }

    public void leave(String simpSessionId) {
        chairmanSessionRegistry.release(simpSessionId)
                .ifPresent(roomId -> runSharingLog(() -> sharingLogService.disconnect(roomId)));
    }

    /**
     * 새 사회자가 되면 다른 기기(시계)에서 발행할 수 있으므로 버전 기준을 초기화하고,
     * 밀려난 사회자가 공유를 멈출 수 있도록 사회자 채널로 현재 활성 사회자를 알린다.
     */
    private ChairmanClaim claimChairman(long roomId, String chairmanSessionId, String simpSessionId) {
        ChairmanClaim claim = chairmanSessionRegistry.claim(roomId, chairmanSessionId, simpSessionId);
        if (claim.isNewChairman()) {
            sharingRoomRegistry.resetVersion(roomId);
            sharingRoomRegistry.clearSnapshot(roomId);
        }
        if (claim == ChairmanClaim.TAKEOVER || claim == ChairmanClaim.REJECTED) {
            notifyActiveChairman(roomId);
        }
        return claim;
    }

    /**
     * 청중은 서버 시각 기준 1초를 넘는 지연을 시계 차이로 보고 보정하지 않으므로,
     * 보관 뒤 흐른 시간 중 온전한 초는 서버가 반영하고, 남은 1초 미만은 서버 시각을 통해 청중이 보정하게 한다.
     */
    private void sendSnapshot(long roomId, @Nullable String sessionId, @Nullable String subscriptionId) {
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        try {
            sharingRoomRegistry.runExclusively(roomId, () -> findSendableSnapshot(roomId)
                    .ifPresent(snapshot -> subscriptionMessageSender.send(
                            sessionId,
                            subscriptionId,
                            ROOM_CHANNEL_PREFIX + roomId,
                            createSnapshotResponse(snapshot)
                    )));
        } catch (RuntimeException exception) {
            log.warn("공유 현재 상태를 새 청중에게 보내지 못했습니다: roomId={}", roomId, exception);
        }
    }

    /**
     * 보낼 수 있는 보관 상태를 찾는다.
     * - 입장 처리 중 사회자 연결이 끊겼을 수 있어, 보내기 직전에 활성 사회자를 다시 확인한다.
     * - 새 청중의 구독으로 직접 보내는 메시지는 룸 채널 중계와 도착 순서가 보장되지 않는다.
     *   버전이 없으면 청중이 뒤늦게 도착한 보관 상태를 걸러낼 수 없으므로 보내지 않는다.
     */
    private Optional<SyncSnapshot> findSendableSnapshot(long roomId) {
        if (!chairmanSessionRegistry.hasActiveChairman(roomId)) {
            return Optional.empty();
        }
        return sharingRoomRegistry.findSnapshot(roomId)
                .filter(snapshot -> snapshot.version() != null);
    }

    /**
     * 보관 상태를 보관 시각부터 온전히 흐른 초만큼 진행한 상태로 만든다.
     * 서버 시각은 보내는 시각이 아니라 그 초만큼 지난 시각으로 담아, 사회자가 그 시각에 보낸 상태 공유와 같게 한다.
     * 남은 시간은 초 단위로 잘린 값이라 1초 미만을 남은 시간에서 빼면 오차가 커지므로, 1초 미만은 청중의 지연 보정에 맡긴다.
     */
    private SharingResponse createSnapshotResponse(SyncSnapshot snapshot) {
        long elapsedSeconds = Duration.between(snapshot.relayedAt(), clock.instant()).toSeconds();
        Instant advancedAt = snapshot.relayedAt().plusSeconds(elapsedSeconds);
        TimerEventDataResponse data = new TimerEventDataResponse(snapshot.data().elapse(elapsedSeconds));
        return new SharingResponse(TimerEventType.SYNC, snapshot.version(), advancedAt.toEpochMilli(), data);
    }

    private void notifyActiveChairman(long roomId) {
        chairmanSessionRegistry.findLatestSessionId(roomId)
                .ifPresent(activeSessionId -> messagingTemplate.convertAndSend(
                        CHAIRMAN_CHANNEL_PREFIX + roomId,
                        ChairmanSharingRequest.replaced(roomId, activeSessionId)
                ));
    }

    private SharingResponse createResponse(SharingRequest request, TimerEvent timerEvent, Instant relayedAt) {
        TimerEventDataResponse data = Optional.ofNullable(timerEvent.getTimerEventData())
                .map(TimerEventDataResponse::new)
                .orElse(null);
        // 참가 정보는 녹음 참여 이벤트에만 싣는다. 다른 이벤트에 함께 보내도 청중에게 전달하지 않는다.
        RecordingJoinResponse recording = Optional.ofNullable(request.recording())
                .filter(ignored -> request.eventType().requiresRecording())
                .map(RecordingJoinResponse::new)
                .orElse(null);
        return new SharingResponse(request.eventType(), request.version(), relayedAt.toEpochMilli(), data, recording);
    }

    private void recordSharingLog(long roomId, TimerEvent timerEvent) {
        if (timerEvent.getEventType() == TimerEventType.FINISHED) {
            runSharingLog(() -> sharingLogService.finish(roomId));
            return;
        }
        if (timerEvent.getEventType() == TimerEventType.ABORT) {
            runSharingLog(() -> sharingLogService.abort(roomId));
            return;
        }
        runSharingLog(() -> sharingLogService.recordEvent(roomId, timerEvent));
    }

    /**
     * 공유 기록은 통계용이므로, 기록에 실패해도 공유 중계는 계속한다.
     */
    private void runSharingLog(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            log.warn("공유 기록에 실패했습니다", exception);
        }
    }

    private void updateRoomStatus(long roomId, TimerEventType eventType) {
        if (eventType == TimerEventType.FINISHED) {
            sharingRoomRegistry.markFinished(roomId);
            return;
        }
        if (eventType == TimerEventType.ABORT) {
            sharingRoomRegistry.markAborted(roomId);
            return;
        }
        sharingRoomRegistry.reopen(roomId);
    }
}
