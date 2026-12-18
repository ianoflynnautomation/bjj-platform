package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Failed charges retry on the owner's days after the due date, then the invoice is past due (T102). */
@Tag("#9214")
class RetryScheduleTest {
    private static final LocalDate DUE = LocalDate.parse("2026-06-01");

    @Test
    void shouldRetryOnDaysOneThreeFiveAndSevenByDefault() {
        List<Integer> days = RetrySchedule.DEFAULT_DAYS;

        assertThat(days).containsExactly(1, 3, 5, 7);
        assertThat(RetrySchedule.nextAttempt(DUE, 1, days)).contains(LocalDate.parse("2026-06-02"));
        assertThat(RetrySchedule.nextAttempt(DUE, 2, days)).contains(LocalDate.parse("2026-06-04"));
        assertThat(RetrySchedule.nextAttempt(DUE, 3, days)).contains(LocalDate.parse("2026-06-06"));
        assertThat(RetrySchedule.nextAttempt(DUE, 4, days)).contains(LocalDate.parse("2026-06-08"));
    }

    @Test
    void shouldStopRetryingOnceTheScheduleRunsOut() {
        assertThat(RetrySchedule.nextAttempt(DUE, 5, RetrySchedule.DEFAULT_DAYS))
                .isEmpty();
        assertThat(RetrySchedule.nextAttempt(DUE, 1, List.of())).isEmpty();
        assertThat(RetrySchedule.nextAttempt(DUE, 2, List.of(2))).isEmpty();
    }

    @Test
    void shouldAcceptOnlyRisingPositiveDays() {
        assertThat(RetrySchedule.valid(List.of(1, 3, 5, 7))).isTrue();
        assertThat(RetrySchedule.valid(List.of())).isTrue();
        assertThat(RetrySchedule.valid(List.of(3, 1))).isFalse();
        assertThat(RetrySchedule.valid(List.of(0, 2))).isFalse();
        assertThat(RetrySchedule.valid(List.of(1, 1))).isFalse();
        assertThat(RetrySchedule.valid(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)))
                .isFalse();
        assertThat(RetrySchedule.valid(List.of(1, 40))).isFalse();
    }
}
