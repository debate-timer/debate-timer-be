package com.debatetimer.dto.member;

import com.debatetimer.domain.member.TimerControlLayout;
import com.debatetimer.domain.member.TimerControlUpdate;

// hideDelay 를 Integer 로 받으면 Jackson 이 3.5 를 3 으로 바꿔 받으므로 Double 로 받아 도메인에서 정수 여부를 검사한다
public record TimerControlUpdateRequest(TimerControlLayout layout, Boolean autoHide, Double hideDelay) {

    public TimerControlUpdate toUpdate() {
        return new TimerControlUpdate(layout, autoHide, hideDelay);
    }
}
