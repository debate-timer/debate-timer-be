package com.debatetimer.domain.sharing;

import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import java.util.Objects;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TimerEventType {

    NEXT(Objects::nonNull),
    BEFORE(Objects::nonNull),
    STOP(Objects::nonNull),
    PLAY(Objects::nonNull),
    RESET(Objects::nonNull),
    TEAM_SWITCH(Objects::nonNull),
    SYNC(Objects::nonNull),
    FINISHED(Objects::isNull),
    // 사회자가 토론 도중 공유를 중단했음을 알린다. 중복·순서 판단에 쓰도록 버전을 반드시 담는다
    ABORT(Objects::isNull),
    // 사회자가 연 다기기 녹음의 참가 정보를 이미 공유 화면을 보고 있는 청중에게 알린다. 참가 정보는 recording 필드로 보내고, 버전을 반드시 담는다
    RECORDING_OPENED(Objects::isNull),
    // 사회자가 다기기 녹음을 끝냈음을 청중에게 알린다. 청중이 끝난 세션을 구분하도록 같은 참가 정보를 recording 필드로 보내고, 버전을 반드시 담는다
    RECORDING_CLOSED(Objects::isNull),
    // 활성 사회자가 없음을 청중에게 알리는 서버 전용 이벤트로, 사회자는 발행할 수 없다
    CHAIRMAN_ABSENT(eventData -> false),
    ;

    private final Predicate<Object> eventDataValidator;

    public void validateEventData(Object eventData) {
        if (!eventDataValidator.test(eventData)) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIMER_EVENT);
        }
    }

    public boolean isSync() {
        return this == SYNC;
    }

    /**
     * 청중 화면의 타이머 상태(진행 여부·남은 시간·순서·발언 팀·종료)를 바꾸는 이벤트인지 판단한다.
     * 현재 상태를 그대로 알리는 동기화와, 타이머와 무관한 녹음·사회자 부재 알림은 바꾸지 않는다.
     */
    public boolean changesTimerState() {
        return this != SYNC && this != RECORDING_OPENED && this != RECORDING_CLOSED && this != CHAIRMAN_ABSENT;
    }

    public boolean requiresVersion() {
        return this == ABORT || this == RECORDING_OPENED || this == RECORDING_CLOSED;
    }

    public boolean requiresRecording() {
        return this == RECORDING_OPENED || this == RECORDING_CLOSED;
    }

    /**
     * 이벤트가 반영된 뒤 청중 화면에 표시될 타임박스 순서를 구한다.
     * 이전·다음 이벤트는 이동하기 전 순서를 담고 있어, 이동한 뒤 순서로 바꾼다.
     */
    public int toDisplayedSequence(int sequence) {
        if (this == NEXT) {
            return sequence + 1;
        }
        if (this == BEFORE) {
            return Math.max(sequence - 1, 0);
        }
        return sequence;
    }
}
