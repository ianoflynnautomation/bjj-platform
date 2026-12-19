package com.bjjeire.api.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The arithmetic of the report and attendance figures (spec 010 slice S10, T164), against hand-computed values. The
 * queries that pick the records are T2 ({@code ReportIT}, {@code AttendanceAnalyticsIT}).
 */
class MetricMathsTest {

    @Test
    @Tag("#9290")
    void shouldSplitAPaymentAcrossItsLinesSoThePartsAddUpExactly() {
        assertThat(MetricMaths.split(7000, List.of(5000, 2000))).containsExactly(5000, 2000);
        // A discount took 10 % off: the payment is smaller than the lines' full prices.
        assertThat(MetricMaths.split(100, List.of(1, 1, 1))).containsExactly(34, 33, 33);
        assertThat(MetricMaths.split(1000, List.of(333, 333, 334))).containsExactly(333, 333, 334);
        assertThat(MetricMaths.split(999, List.of(0, 0))).containsExactly(999, 0);
        assertThat(MetricMaths.split(500, List.of())).isEmpty();
        assertThat(MetricMaths.split(10, List.of(1, 2)).stream()
                        .mapToInt(Integer::intValue)
                        .sum())
                .isEqualTo(10);
    }

    @Test
    @Tag("#9290")
    void shouldNameADeskSaleItemWithoutItsQuantity() {
        assertThat(MetricMaths.item("2 × Rashguard")).isEqualTo("Rashguard");
        assertThat(MetricMaths.item("Rashguard")).isEqualTo("Rashguard");
        assertThat(MetricMaths.item(null)).isEqualTo("sale");
    }

    @Test
    @Tag("#9290")
    void shouldWorkOutChurnInBasisPointsAndHowLongMembersStay() {
        assertThat(MetricMaths.churnBasisPoints(2, 4)).isEqualTo(5000);
        assertThat(MetricMaths.churnBasisPoints(2, 3)).isEqualTo(6666);
        assertThat(MetricMaths.churnBasisPoints(1, 0)).isZero();
        assertThat(MetricMaths.days(LocalDate.parse("2025-12-01"), LocalDate.parse("2026-04-10")))
                .isEqualTo(130);
        assertThat(MetricMaths.averageDays(List.of(73L, 130L))).isEqualTo(101);
        assertThat(MetricMaths.averageDays(List.of())).isZero();
    }

    @Test
    @Tag("#9301")
    void shouldMeasureFillAgainstPlacesAndJudgeItAgainstTheChosenLevels() {
        assertThat(MetricMaths.fillPercent(18, 20)).isEqualTo(90.0);
        assertThat(MetricMaths.averageFill(List.of(90.0, 80.0))).isEqualTo(85);
        assertThat(MetricMaths.averageFill(List.of(33.4, 33.3))).isEqualTo(33);
        assertThat(MetricMaths.status(85, 25, 80)).isEqualTo("fills");
        assertThat(MetricMaths.status(80, 25, 80)).isEqualTo("fills");
        assertThat(MetricMaths.status(25, 25, 80)).isEqualTo("between");
        assertThat(MetricMaths.status(24, 25, 80)).isEqualTo("under");
    }
}
