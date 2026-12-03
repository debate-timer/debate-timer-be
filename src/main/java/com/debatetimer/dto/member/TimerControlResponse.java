package com.debatetimer.dto.member;

import com.debatetimer.domain.member.TimerControl;
import com.debatetimer.domain.member.TimerControlLayout;

public record TimerControlResponse(TimerControlLayout layout, boolean autoHide, int hideDelay) {

    public TimerControlResponse(TimerControl timerControl) {
        this(timerControl.getLayout(), timerControl.isAutoHide(), timerControl.getHideDelay());
    }
}
