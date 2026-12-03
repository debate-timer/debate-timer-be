package com.debatetimer.domain.member;

import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;
import lombok.Getter;

/**
 * 타이머 조작부 설정
 * - member 테이블의 timer_control JSON 컬럼에 저장한다.
 * - layout 이 CLASSIC 이어도 autoHide, hideDelay 는 저장된 값을 유지한다.
 */
@Getter
public class TimerControl {

    public static final int MIN_HIDE_DELAY = 1;
    public static final int MAX_HIDE_DELAY = 5;
    private static final TimerControlLayout DEFAULT_LAYOUT = TimerControlLayout.DOCK;
    private static final boolean DEFAULT_AUTO_HIDE = false;
    private static final int DEFAULT_HIDE_DELAY = 3;

    private final TimerControlLayout layout;
    private final boolean autoHide;
    private final int hideDelay;

    @JsonCreator
    private TimerControl(
            @JsonProperty("layout") TimerControlLayout layout,
            @JsonProperty("autoHide") boolean autoHide,
            @JsonProperty("hideDelay") int hideDelay
    ) {
        this.layout = layout;
        this.autoHide = autoHide;
        this.hideDelay = hideDelay;
    }

    public static TimerControl defaults() {
        return new TimerControl(DEFAULT_LAYOUT, DEFAULT_AUTO_HIDE, DEFAULT_HIDE_DELAY);
    }

    // null 인 값은 기존 값을 유지한다
    public TimerControl update(TimerControlUpdate update) {
        TimerControlLayout updatedLayout = update.layout() == null ? layout : update.layout();
        boolean updatedAutoHide = update.autoHide() == null ? autoHide : update.autoHide();
        int updatedHideDelay = update.hideDelay() == null ? hideDelay : toHideDelay(update.hideDelay());
        return new TimerControl(updatedLayout, updatedAutoHide, updatedHideDelay);
    }

    // 소수는 반올림하지 않고 거절한다
    private int toHideDelay(double hideDelay) {
        if (hideDelay != Math.floor(hideDelay) || hideDelay < MIN_HIDE_DELAY || hideDelay > MAX_HIDE_DELAY) {
            throw new DTClientErrorException(ClientErrorCode.INVALID_TIMER_CONTROL_HIDE_DELAY);
        }
        return (int) hideDelay;
    }

    // JSON 컬럼 변경 감지가 값 비교로 동작하도록 직접 재정의한다
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimerControl that)) {
            return false;
        }
        return autoHide == that.autoHide
                && hideDelay == that.hideDelay
                && layout == that.layout;
    }

    @Override
    public int hashCode() {
        return Objects.hash(layout, autoHide, hideDelay);
    }
}
