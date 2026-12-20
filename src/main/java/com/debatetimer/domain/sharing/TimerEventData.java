package com.debatetimer.domain.sharing;

import com.debatetimer.domain.customize.CustomizeBoxType;
import com.debatetimer.domain.customize.Stance;
import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class TimerEventData {

    @NotNull
    private final CustomizeBoxType timerType;

    private final int sequence;

    @Nullable
    private final Stance currentTeam;

    private final long remainingTime;

    @Nullable
    private final Boolean isRunning;

    @Nullable
    private final Long prosRemainingTime;

    @Nullable
    private final Long consRemainingTime;

    // 청중이 처음 불러온 뒤 사회자가 수정했을 수 있는 현재 타임박스의 시간 설정 (초 단위)
    @Nullable
    private final Integer time;

    @Nullable
    private final Integer timePerTeam;

    @Nullable
    private final Integer timePerSpeaking;

    public TimerEventData(
            CustomizeBoxType timerType,
            int sequence,
            @Nullable Stance currentTeam,
            long remainingTime,
            @Nullable Boolean isRunning,
            @Nullable Long prosRemainingTime,
            @Nullable Long consRemainingTime
    ) {
        this(timerType, sequence, currentTeam, remainingTime, isRunning, prosRemainingTime, consRemainingTime,
                null, null, null);
    }

    public TimerEventData(
            CustomizeBoxType timerType,
            int sequence,
            @Nullable Stance currentTeam,
            long remainingTime,
            @Nullable Boolean isRunning,
            @Nullable Long prosRemainingTime,
            @Nullable Long consRemainingTime,
            @Nullable Integer time,
            @Nullable Integer timePerTeam,
            @Nullable Integer timePerSpeaking
    ) {
        validateCurrentTeam(timerType, currentTeam);
        validateTimeBoxTimes(timerType, time, timePerTeam, timePerSpeaking);
        this.timerType = timerType;
        this.sequence = sequence;
        this.currentTeam = currentTeam;
        this.remainingTime = remainingTime;
        this.isRunning = isRunning;
        this.prosRemainingTime = prosRemainingTime;
        this.consRemainingTime = consRemainingTime;
        this.time = time;
        this.timePerTeam = timePerTeam;
        this.timePerSpeaking = timePerSpeaking;
    }

    private void validateCurrentTeam(CustomizeBoxType timerType, Stance currentTeam) {
        if (timerType.isTimeBased() && currentTeam == null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIME_BASED_TIMER_EVENT_DATA);
        }

        if (!timerType.isTimeBased() && currentTeam != null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_NORMAL_TIMER_EVENT_DATA);
        }
    }

    private void validateTimeBoxTimes(
            CustomizeBoxType timerType,
            @Nullable Integer time,
            @Nullable Integer timePerTeam,
            @Nullable Integer timePerSpeaking
    ) {
        if (timerType.isTimeBased() && time != null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIME_BASED_TIMER_EVENT_DATA);
        }
        if (timerType.isNotTimeBased() && (timePerTeam != null || timePerSpeaking != null)) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_NORMAL_TIMER_EVENT_DATA);
        }
        if (timePerTeam == null && timePerSpeaking != null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIME_BASED_TIMER_EVENT_DATA);
        }
        validatePositive(time);
        validatePositive(timePerTeam);
        validatePositive(timePerSpeaking);
        if (timePerTeam != null && timePerSpeaking != null && timePerTeam < timePerSpeaking) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIME_BASED_TIME);
        }
    }

    private void validatePositive(@Nullable Integer time) {
        if (time != null && time <= 0) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIME_BOX_TIME);
        }
    }

    /**
     * 재생 중인 타이머에서 주어진 시간(초)이 흐른 뒤의 상태를 구한다.
     * - 정지 상태면 그대로 둔다.
     * - 일반 타이머는 초과 시간을 보여주므로 음수까지 줄인다.
     * - 자유토론 타이머는 현재 팀의 발언 시간과 총 남은 시간만 0까지 줄인다.
     */
    public TimerEventData elapse(long elapsedSeconds) {
        if (!Boolean.TRUE.equals(isRunning) || elapsedSeconds <= 0) {
            return this;
        }
        if (timerType.isNotTimeBased()) {
            return withRemainingTimes(remainingTime - elapsedSeconds, prosRemainingTime, consRemainingTime);
        }
        return withRemainingTimes(
                Math.max(0, remainingTime - elapsedSeconds),
                currentTeam == Stance.PROS ? decreaseToZero(prosRemainingTime, elapsedSeconds) : prosRemainingTime,
                currentTeam == Stance.CONS ? decreaseToZero(consRemainingTime, elapsedSeconds) : consRemainingTime
        );
    }

    private TimerEventData withRemainingTimes(
            long remainingTime,
            @Nullable Long prosRemainingTime,
            @Nullable Long consRemainingTime
    ) {
        return new TimerEventData(timerType, sequence, currentTeam, remainingTime, isRunning,
                prosRemainingTime, consRemainingTime, time, timePerTeam, timePerSpeaking);
    }

    @Nullable
    private Long decreaseToZero(@Nullable Long time, long elapsedSeconds) {
        if (time == null) {
            return null;
        }
        return Math.max(0, time - elapsedSeconds);
    }

    public void validateSyncable() {
        if (isRunning == null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_SYNC_TIMER_EVENT_DATA);
        }

        if (timerType.isTimeBased() && (prosRemainingTime == null || consRemainingTime == null)) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_SYNC_TIMER_EVENT_DATA);
        }
    }
}
