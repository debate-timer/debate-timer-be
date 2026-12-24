package com.debatetimer.dto.member;

import com.debatetimer.domain.member.TimerControlLayout;
import com.debatetimer.domain.member.TimerControlUpdate;

public record TimerControlUpdateRequest(TimerControlLayout layout, Boolean autoHide) {

    public TimerControlUpdate toUpdate() {
        return new TimerControlUpdate(layout, autoHide);
    }
}
