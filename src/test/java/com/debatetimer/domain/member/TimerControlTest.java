package com.debatetimer.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TimerControlTest {

    @Nested
    class Defaults {

        @Test
        void 기본값은_도크_레이아웃_고정이다() {
            TimerControl timerControl = TimerControl.defaults();

            assertAll(
                    () -> assertThat(timerControl.getLayout()).isEqualTo(TimerControlLayout.DOCK),
                    () -> assertThat(timerControl.isAutoHide()).isFalse()
            );
        }
    }

    @Nested
    class Json {

        private final ObjectMapper objectMapper = new ObjectMapper();

        @Test
        void 저장된_값에_더_이상_쓰지_않는_hideDelay_가_남아_있어도_읽는다() throws Exception {
            TimerControl timerControl = objectMapper.readValue(
                    "{\"layout\": \"CLASSIC\", \"autoHide\": true, \"hideDelay\": 3}", TimerControl.class);

            assertAll(
                    () -> assertThat(timerControl.getLayout()).isEqualTo(TimerControlLayout.CLASSIC),
                    () -> assertThat(timerControl.isAutoHide()).isTrue()
            );
        }

        @Test
        void hideDelay_없이_저장한다() throws Exception {
            String json = objectMapper.writeValueAsString(TimerControl.defaults());

            assertThat(json).isEqualTo("{\"layout\":\"DOCK\",\"autoHide\":false}");
        }
    }

    @Nested
    class Update {

        private final TimerControl timerControl = TimerControl.defaults();

        @Test
        void 모든_값을_변경한다() {
            TimerControl updated = timerControl.update(new TimerControlUpdate(TimerControlLayout.CLASSIC, true));

            assertAll(
                    () -> assertThat(updated.getLayout()).isEqualTo(TimerControlLayout.CLASSIC),
                    () -> assertThat(updated.isAutoHide()).isTrue()
            );
        }

        @Test
        void null_인_값은_기존_값을_유지한다() {
            TimerControl updated = timerControl.update(new TimerControlUpdate(null, true));

            assertAll(
                    () -> assertThat(updated.getLayout()).isEqualTo(TimerControlLayout.DOCK),
                    () -> assertThat(updated.isAutoHide()).isTrue()
            );
        }
    }
}
