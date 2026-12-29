package com.mytime.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlannerDayTest {

    private static final LocalDate DEC_31 = LocalDate.of(2026, 12, 31);

    @Test
    void 새벽_3시_전은_전날에_속한다() {
        assertThat(PlannerDay.dateOf(LocalDateTime.of(2027, 1, 1, 2, 59))).isEqualTo(DEC_31);
        assertThat(PlannerDay.dateOf(LocalDateTime.of(2027, 1, 1, 3, 0))).isEqualTo(DEC_31.plusDays(1));
    }

    @Test
    void 새벽_3시부터_지난_분으로_바꾸고_되돌린다() {
        assertThat(PlannerDay.offsetOf(LocalTime.of(3, 0))).isZero();
        assertThat(PlannerDay.offsetOf(LocalTime.of(0, 30))).isEqualTo(1290);
        assertThat(PlannerDay.toDateTime(DEC_31, 1290)).isEqualTo(LocalDateTime.of(2027, 1, 1, 0, 30));
        assertThat(PlannerDay.toDateTime(DEC_31, 1440)).isEqualTo(LocalDateTime.of(2027, 1, 1, 3, 0));
    }

    @ParameterizedTest
    @CsvSource({"600,600", "610,600", "-10,60", "1430,1450", "605,620"})
    void 잘못된_구간은_만들_수_없다(int start, int end) {
        assertThatIllegalArgumentException().isThrownBy(() -> new TimeRange(start, end));
    }

    @Test
    void 맞닿은_구간은_겹치지_않는다() {
        TimeRange first = new TimeRange(0, 60);
        assertThat(first.overlaps(new TimeRange(60, 120))).isFalse();
        assertThat(first.overlaps(new TimeRange(50, 120))).isTrue();
    }
}
