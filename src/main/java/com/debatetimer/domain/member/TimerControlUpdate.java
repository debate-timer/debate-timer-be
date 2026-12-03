package com.debatetimer.domain.member;

// 타이머 조작부 설정 변경 값. null 인 값은 기존 값을 유지한다
public record TimerControlUpdate(TimerControlLayout layout, Boolean autoHide, Double hideDelay) {

    public static final TimerControlUpdate EMPTY = new TimerControlUpdate(null, null, null);

    public boolean isEmpty() {
        return layout == null && autoHide == null && hideDelay == null;
    }
}
