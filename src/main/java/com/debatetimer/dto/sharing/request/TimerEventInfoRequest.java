package com.debatetimer.dto.sharing.request;

import com.debatetimer.domain.customize.CustomizeBoxType;
import com.debatetimer.domain.customize.Stance;
import com.debatetimer.domain.sharing.TimerEventData;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;

public record TimerEventInfoRequest(
        @NotNull
        CustomizeBoxType timerType,

        @Nullable
        Stance currentTeam,

        int sequence,
        long remainingTime,

        @Nullable
        Boolean isRunning,

        @Nullable
        Long prosRemainingTime,

        @Nullable
        Long consRemainingTime,

        // 동기화 이벤트에서 청중이 수정된 시간표를 반영하도록 싣는 현재 타임박스의 시간 설정 (초 단위)
        @Nullable
        Integer time,

        @Nullable
        Integer timePerTeam,

        @Nullable
        Integer timePerSpeaking
) {

    public TimerEventInfoRequest(
            CustomizeBoxType timerType,
            @Nullable Stance currentTeam,
            int sequence,
            long remainingTime,
            @Nullable Boolean isRunning,
            @Nullable Long prosRemainingTime,
            @Nullable Long consRemainingTime
    ) {
        this(timerType, currentTeam, sequence, remainingTime, isRunning, prosRemainingTime, consRemainingTime,
                null, null, null);
    }

    public TimerEventData toTimerEventInfo() {
        return new TimerEventData(
                timerType,
                sequence,
                currentTeam,
                remainingTime,
                isRunning,
                prosRemainingTime,
                consRemainingTime,
                time,
                timePerTeam,
                timePerSpeaking
        );
    }
}
