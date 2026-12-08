package com.debatetimer.dto.member;

import com.debatetimer.domain.member.Language;
import com.debatetimer.domain.member.MemberSettings;
import java.math.BigDecimal;

public record MemberSettingsResponse(Language language, BigDecimal volume, TimerControlResponse timerControl) {

    public MemberSettingsResponse(MemberSettings settings) {
        this(settings.getLanguage(), settings.getVolume(), new TimerControlResponse(settings.getTimerControl()));
    }
}
