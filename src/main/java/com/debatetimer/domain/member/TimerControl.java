package com.debatetimer.domain.member;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;
import lombok.Getter;

/**
 * 타이머 조작부 설정
 * - member 테이블의 timer_control JSON 컬럼에 저장한다.
 * - layout 이 CLASSIC 이어도 autoHide 는 저장된 값을 유지한다.
 * - 도크 자동 숨김 지연은 FE 에서 5초로 고정하므로 저장하지 않는다. 예전에 저장된 hideDelay 는 읽을 때 무시한다.
 */
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class TimerControl {

    private static final TimerControlLayout DEFAULT_LAYOUT = TimerControlLayout.DOCK;
    private static final boolean DEFAULT_AUTO_HIDE = false;

    private final TimerControlLayout layout;
    private final boolean autoHide;

    @JsonCreator
    private TimerControl(
            @JsonProperty("layout") TimerControlLayout layout,
            @JsonProperty("autoHide") boolean autoHide
    ) {
        this.layout = layout;
        this.autoHide = autoHide;
    }

    public static TimerControl defaults() {
        return new TimerControl(DEFAULT_LAYOUT, DEFAULT_AUTO_HIDE);
    }

    // null 인 값은 기존 값을 유지한다
    public TimerControl update(TimerControlUpdate update) {
        TimerControlLayout updatedLayout = update.layout() == null ? layout : update.layout();
        boolean updatedAutoHide = update.autoHide() == null ? autoHide : update.autoHide();
        return new TimerControl(updatedLayout, updatedAutoHide);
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
                && layout == that.layout;
    }

    @Override
    public int hashCode() {
        return Objects.hash(layout, autoHide);
    }
}
