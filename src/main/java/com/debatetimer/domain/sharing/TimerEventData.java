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

    public void validateSyncable() {
        if (isRunning == null) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_SYNC_TIMER_EVENT_DATA);
        }

        if (timerType.isTimeBased() && (prosRemainingTime == null || consRemainingTime == null)) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_SYNC_TIMER_EVENT_DATA);
        }
    }
}
