package com.debatetimer.dto.member;

import com.debatetimer.domain.member.Language;
import com.debatetimer.domain.member.TimerControlUpdate;

public record MemberSettingsUpdateRequest(Language language, Double volume, TimerControlUpdateRequest timerControl) {

    public TimerControlUpdate toTimerControlUpdate() {
        if (timerControl == null) {
            return TimerControlUpdate.EMPTY;
        }
        return timerControl.toUpdate();
    }
}
