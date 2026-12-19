package com.bjjeire.api.forecast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.bjjeire.api.forecast.ForecastMaths.Cohort;
import com.bjjeire.api.forecast.ForecastMaths.History;
import com.bjjeire.api.forecast.ForecastMaths.Inputs;
import com.bjjeire.api.forecast.ForecastMaths.NewLocation;
import com.bjjeire.api.forecast.ForecastMaths.Observation;
import com.bjjeire.api.forecast.ForecastMaths.Projection;
import com.bjjeire.api.forecast.ForecastMaths.Rates;
import com.bjjeire.api.forecast.ForecastMaths.WhatIf;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The forecast's rules (spec 010 slice S11, T179): scheduled charges weighted by survival, expected joiners and class
 * packs, the seeded bootstrap range, renewals only on a short history, and what-ifs. The records each input is read
 * from are T2 ({@code ForecastIT}).
 */
class ForecastMathsTest {
    private static final List<YearMonth> THREE_MONTHS =
            List.of(YearMonth.of(2026, 6), YearMonth.of(2026, 7), YearMonth.of(2026, 8));

    @Test
    @Tag("#9310")
    void shouldProjectScheduledChargesWeightedBySurvivalPlusJoinersAndPacks() {
        Inputs inputs = new Inputs(
                THREE_MONTHS,
                0.5,
                List.of(new Cohort("monthly", 4, new long[] {0, 6000, 6000})),
                flat(0.1),
                steady(12, 0.1, 2, 1000),
                5000,
                false);

        Projection projection = ForecastMaths.project(inputs, WhatIf.NONE);

        // Month 0, half left: 2 joiners x 0.5 x 5000, and half the packs.
        // Month 1: 6000 x 0.9; month 0's joiner x 5000 x 0.9, 2 x 5000; packs 1000.
        // Month 2: 6000 x 0.81; 1 x 5000 x 0.81, 2 x 5000 x 0.9, 2 x 5000; packs 1000.
        assertThat(projection.expected()).containsExactly(5500, 20900, 28910);
        // Every history month is the same, so every resample is the base.
        assertThat(projection.low()).containsExactly(projection.expected());
        assertThat(projection.high()).containsExactly(projection.expected());
    }

    @Test
    @Tag("#9310")
    void shouldEstimateCancellationRatesByPlanAndTenureBandFallingBackWhenThinlyObserved() {
        List<Observation> seen = new ArrayList<>();
        // Monthly, first three months: 20 observed, 4 cancelled.
        observe(seen, "monthly", 1, 20, 4);
        // Monthly, a year or more: 40 observed, 2 cancelled.
        observe(seen, "monthly", 14, 40, 2);
        // Kids, first three months: only 5 observed, 1 cancelled: too few to stand alone.
        observe(seen, "kids", 0, 5, 1);

        Rates rates = Rates.estimate(seen);

        assertThat(ForecastMaths.band(0)).isZero();
        assertThat(ForecastMaths.band(2)).isZero();
        assertThat(ForecastMaths.band(3)).isEqualTo(1);
        assertThat(ForecastMaths.band(11)).isEqualTo(1);
        assertThat(ForecastMaths.band(12)).isEqualTo(2);
        assertThat(rates.rate("monthly", 1)).isCloseTo(0.2, within(1e-9));
        assertThat(rates.rate("monthly", 20)).isCloseTo(0.05, within(1e-9));
        // Kids falls back to its band over every plan: 5 of 25.
        assertThat(rates.rate("kids", 0)).isCloseTo(0.2, within(1e-9));
        // Nobody seen in the middle band: the overall rate, 7 of 65.
        assertThat(rates.rate("monthly", 6)).isCloseTo(7.0 / 65, within(1e-9));
        // A joiner has no plan yet: the band over every plan.
        assertThat(rates.rate(null, 0)).isCloseTo(0.2, within(1e-9));
        assertThat(Rates.estimate(List.of()).rate("monthly", 0)).isZero();
    }

    /**
     * SC-006: a gym with twelve months of billing. A forecast made then for the next three months holds the actual
     * revenue in its range at least 80 % of the time. Two hundred gyms, each its own seeded history, so the share is
     * measured to within about two points.
     */
    @Test
    @Tag("#9310")
    void shouldHoldTheNextThreeMonthsActualsInTheRangeAtLeastEightyPercentOfTheTimeAfterAYearOfBilling() {
        int inside = 0;
        int months = 0;
        int[] byMonth = new int[3];
        for (int gym = 0; gym < 200; gym++) {
            SimulatedGym simulated = SimulatedGym.run(1_000 + gym, 12);
            Projection projection = ForecastMaths.project(simulated.inputs(), WhatIf.NONE);
            for (int month = 0; month < 3; month++) {
                long actual = simulated.actuals()[month];
                months++;
                if (actual >= projection.low()[month] && actual <= projection.high()[month]) {
                    inside++;
                    byMonth[month]++;
                }
                assertThat(projection.low()[month])
                        .isLessThanOrEqualTo(projection.expected()[month]);
                assertThat(projection.high()[month])
                        .isGreaterThanOrEqualTo(projection.expected()[month]);
            }
        }
        assertThat((double) inside / months)
                .as(inside + " of " + months + ", by month " + Arrays.toString(byMonth))
                .isGreaterThanOrEqualTo(0.8);
    }

    @Test
    @Tag("#9310")
    void shouldGiveTheSameForecastForTheSameInputs() {
        SimulatedGym simulated = SimulatedGym.run(7, 9);
        Projection first = ForecastMaths.project(simulated.inputs(), WhatIf.NONE);
        Projection second = ForecastMaths.project(simulated.inputs(), WhatIf.NONE);
        assertThat(second.low()).containsExactly(first.low());
        assertThat(second.high()).containsExactly(first.high());
        assertThat(first.high()[2]).isGreaterThan(first.low()[2]);
    }

    @Test
    @Tag("#9310")
    void shouldWeightJoinersBySeasonOnceTwoYearsOfHistoryExist() {
        List<YearMonth> past = new ArrayList<>();
        double[] joins = new double[24];
        for (int month = 0; month < 24; month++) {
            YearMonth when = YearMonth.of(2024, 1).plusMonths(month);
            past.add(when);
            joins[month] = when.getMonthValue() == 12 ? 16 : 4;
        }
        History history = new History(past, new double[24], joins, new double[24]);
        Inputs inputs = new Inputs(
                List.of(YearMonth.of(2026, 11), YearMonth.of(2026, 12)), 1.0, List.of(), flat(0), history, 1000, false);

        Projection projection = ForecastMaths.project(inputs, WhatIf.NONE);

        // The last twelve months average 5 joiners; December runs at 3.2 times the average, other months 0.8.
        assertThat(projection.expected()).containsExactly(4000, 20000);
    }

    @Test
    @Tag("#9311")
    void shouldProjectScheduledRenewalsOnlyWithAShortHistory() {
        Inputs inputs = new Inputs(
                THREE_MONTHS,
                0.5,
                List.of(new Cohort("monthly", 1, new long[] {6000, 6000, 6000})),
                flat(0.3),
                steady(2, 0.3, 5, 900),
                5000,
                true);

        Projection projection = ForecastMaths.project(inputs, WhatIf.NONE);

        assertThat(projection.expected()).containsExactly(6000, 6000, 6000);
        assertThat(projection.low()).containsExactly(projection.expected());
        assertThat(projection.high()).containsExactly(projection.expected());
    }

    @Test
    @Tag("#9312")
    void shouldShowEachWhatIfAgainstTheSameBase() {
        Inputs inputs = new Inputs(
                THREE_MONTHS,
                1.0,
                List.of(new Cohort("monthly", 4, new long[] {6000, 6000, 6000})),
                flat(0.1),
                steady(12, 0.1, 2, 1000),
                5000,
                false);
        long[] base = ForecastMaths.project(inputs, WhatIf.NONE).expected();

        // A 10 % price rise applies from next month, to renewals and joiners alike.
        long[] dearer =
                ForecastMaths.project(inputs, new WhatIf(10, 0, 0, null)).expected();
        assertThat(dearer[0]).isEqualTo(base[0]);
        // Month 1: renewals 6000 x 0.9 x 1.1; joiners 2 x 5000 x 0.9 x 1.1 + 2 x 5000 x 1.1; packs 1000.
        assertThat(dearer[1]).isEqualTo(Math.round(5940 + 9900 + 11000 + 1000.0));

        long[] fewerCancellations =
                ForecastMaths.project(inputs, new WhatIf(0, 0, -50, null)).expected();
        // Month 1: 6000 x 0.95; 2 x 5000 x 0.95 + 2 x 5000; 1000.
        assertThat(fewerCancellations[1]).isEqualTo(5700 + 9500 + 10000 + 1000);

        long[] moreJoiners =
                ForecastMaths.project(inputs, new WhatIf(0, 50, 0, null)).expected();
        // Month 0: 6000 + 3 x 5000 + 1000.
        assertThat(moreJoiners[0]).isEqualTo(6000 + 15000 + 1000);

        long[] newLocation = ForecastMaths.project(
                        inputs, new WhatIf(0, 0, 0, new NewLocation(YearMonth.of(2026, 7), 10, 4000)))
                .expected();
        assertThat(newLocation[0]).isEqualTo(base[0]);
        // Month 1: 10 joiners at 4000; month 2: those 10 x 0.9, plus 10 more.
        assertThat(newLocation[1] - base[1]).isEqualTo(40000);
        assertThat(newLocation[2] - base[2]).isEqualTo(36000 + 40000);
    }

    // --- helpers ---

    private static Rates flat(double rate) {
        return new Rates(Map.of(), new double[] {rate, rate, rate}, rate);
    }

    private static History steady(int months, double churn, double joins, double packs) {
        List<YearMonth> past = new ArrayList<>();
        for (int month = 0; month < months; month++) {
            past.add(YearMonth.of(2026, 6).minusMonths(months - month));
        }
        double[] churnRates = new double[months];
        double[] joinCounts = new double[months];
        double[] packRevenue = new double[months];
        Arrays.fill(churnRates, churn);
        Arrays.fill(joinCounts, joins);
        Arrays.fill(packRevenue, packs);
        return new History(past, churnRates, joinCounts, packRevenue);
    }

    private static void observe(List<Observation> seen, String plan, int tenure, int count, int cancelled) {
        for (int index = 0; index < count; index++) {
            seen.add(new Observation(plan, tenure, index < cancelled));
        }
    }

    /**
     * A gym simulated month by month: everyone active at the start of a month pays 6000, joiners pay 6000 in the month
     * they join, class packs bring about 1500, and at each month's end a member cancels with the chance their tenure
     * band carries. The first {@code history} months are the history; the three after them are the actuals.
     */
    private record SimulatedGym(Inputs inputs, long[] actuals) {
        private static final int PRICE = 6000;
        private static final double[] CHANCE = {0.06, 0.03, 0.015};

        static SimulatedGym run(long seed, int history) {
            Random random = new Random(seed);
            List<Integer> tenures = new ArrayList<>();
            for (int member = 0; member < 150; member++) {
                tenures.add(random.nextInt(37));
            }
            List<YearMonth> past = new ArrayList<>();
            double[] churn = new double[history];
            double[] joins = new double[history];
            double[] packs = new double[history];
            List<Observation> seen = new ArrayList<>();
            List<Cohort> cohorts = new ArrayList<>();
            long[] actuals = new long[3];
            YearMonth first = YearMonth.of(2025, 6);
            for (int month = 0; month < history + 3; month++) {
                if (month == history) {
                    Map<Integer, Integer> byTenure = new TreeMap<>();
                    tenures.forEach(tenure -> byTenure.merge(tenure, 1, Integer::sum));
                    byTenure.forEach((tenure, count) -> cohorts.add(new Cohort("monthly", tenure, new long[] {
                        (long) PRICE * count, (long) PRICE * count, (long) PRICE * count
                    })));
                }
                int joined = poisson(random, 6);
                long pack = Math.max(0, Math.round(1500 + random.nextGaussian() * 300));
                long revenue = (long) tenures.size() * PRICE + (long) joined * PRICE + pack;
                for (int join = 0; join < joined; join++) {
                    tenures.add(0);
                }
                int exposed = tenures.size();
                int cancelled = 0;
                List<Integer> next = new ArrayList<>();
                for (int tenure : tenures) {
                    boolean cancels = random.nextDouble() < CHANCE[ForecastMaths.band(tenure)];
                    if (month < history) {
                        seen.add(new Observation("monthly", tenure, cancels));
                    }
                    if (cancels) {
                        cancelled++;
                    } else {
                        next.add(tenure + 1);
                    }
                }
                tenures = next;
                if (month < history) {
                    past.add(first.plusMonths(month));
                    churn[month] = (double) cancelled / exposed;
                    joins[month] = joined;
                    packs[month] = pack;
                } else {
                    actuals[month - history] = revenue;
                }
            }
            Inputs inputs = new Inputs(
                    List.of(first.plusMonths(history), first.plusMonths(history + 1), first.plusMonths(history + 2)),
                    1.0,
                    cohorts,
                    Rates.estimate(seen),
                    new History(past, churn, joins, packs),
                    PRICE,
                    false);
            return new SimulatedGym(inputs, actuals);
        }

        private static int poisson(Random random, double mean) {
            double limit = Math.exp(-mean);
            double product = random.nextDouble();
            int count = 0;
            while (product > limit) {
                product *= random.nextDouble();
                count++;
            }
            return count;
        }
    }
}
