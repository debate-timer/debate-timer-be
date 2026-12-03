package com.debatetimer.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.debatetimer.exception.custom.DTClientErrorException;
import com.debatetimer.exception.errorcode.ClientErrorCode;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimerControlTest {

    @Nested
    class Defaults {

        @Test
        void 기본값은_도크_레이아웃_고정_3초이다() {
            TimerControl timerControl = TimerControl.defaults();

            assertAll(
                    () -> assertThat(timerControl.getLayout()).isEqualTo(TimerControlLayout.DOCK),
                    () -> assertThat(timerControl.isAutoHide()).isFalse(),
                    () -> assertThat(timerControl.getHideDelay()).isEqualTo(3)
            );
        }
    }

    @Nested
    class Update {

        private final TimerControl timerControl = TimerControl.defaults();

        @Test
        void 모든_값을_변경한다() {
            TimerControl updated = timerControl.update(new TimerControlUpdate(TimerControlLayout.CLASSIC, true, 5.0));

            assertAll(
                    () -> assertThat(updated.getLayout()).isEqualTo(TimerControlLayout.CLASSIC),
                    () -> assertThat(updated.isAutoHide()).isTrue(),
                    () -> assertThat(updated.getHideDelay()).isEqualTo(5)
            );
        }

        @Test
        void null_인_값은_기존_값을_유지한다() {
            TimerControl updated = timerControl.update(new TimerControlUpdate(null, true, null));

            assertAll(
                    () -> assertThat(updated.getLayout()).isEqualTo(TimerControlLayout.DOCK),
                    () -> assertThat(updated.isAutoHide()).isTrue(),
                    () -> assertThat(updated.getHideDelay()).isEqualTo(3)
            );
        }

        @ParameterizedTest
        @ValueSource(doubles = {1.0, 5.0})
        void 지연_시간은_경계값을_허용한다(double hideDelay) {
            TimerControl updated = timerControl.update(new TimerControlUpdate(null, null, hideDelay));

            assertThat(updated.getHideDelay()).isEqualTo((int) hideDelay);
        }

        @ParameterizedTest
        @ValueSource(doubles = {0.0, 6.0, -1.0, 2.5, 4.9999})
        void 지연_시간이_범위를_벗어나거나_정수가_아니면_예외를_던진다(double hideDelay) {
            assertThatThrownBy(() -> timerControl.update(new TimerControlUpdate(null, null, hideDelay)))
                    .isInstanceOf(DTClientErrorException.class)
                    .hasMessage(ClientErrorCode.INVALID_TIMER_CONTROL_HIDE_DELAY.getMessage());
        }
    }
}
