package com.debatetimer.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

class TimerControlUpdateTest {

    @Test
    void 모든_값이_null_이면_빈_변경이다() {
        assertThat(TimerControlUpdate.EMPTY.isEmpty()).isTrue();
    }

    @Test
    void 하나라도_값이_있으면_빈_변경이_아니다() {
        assertAll(
                () -> assertThat(new TimerControlUpdate(TimerControlLayout.CLASSIC, null, null).isEmpty()).isFalse(),
                () -> assertThat(new TimerControlUpdate(null, false, null).isEmpty()).isFalse(),
                () -> assertThat(new TimerControlUpdate(null, null, 3.0).isEmpty()).isFalse()
        );
    }
}
