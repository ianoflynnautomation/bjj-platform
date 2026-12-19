package com.bjjeire.api.forecast;

import java.time.YearMonth;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The forecast's fixed rules (spec 010 slice S11, ADR-0034, research R4). Each membership's own schedule is weighted by
 * the chance it is still running, from the organisation's cancellation rate by plan and tenure band. Expected joiners
 * and class packs come from the monthly averages of the last twelve months, weighted by season once two years exist.
 * The range is the 10th and 90th percentile of {@value #RESAMPLES} bootstrap resamples of the monthly rates, drawn from
 * a fixed seed, so the same records always give the same forecast. Nothing here reads a database.
 */
final class ForecastMaths {
    /** Resamples behind the range. */
    static final int RESAMPLES = 1000;

    /** The fixed seed: the same inputs give the same range. */
    static final long SEED = 9310L;

    /** Under this many months of billing history the forecast is renewals only, and uncertain (#9311). */
    static final int SHORT_HISTORY = 3;

    /** Months of history the averages read. */
    static final int WINDOW = 12;

    /** Months of history before joiners are weighted by season. */
    static final int SEASONAL_HISTORY = 24;

    /** Fewer observations than this in a plan's band, or a band, and the wider rate is used instead. */
    static final int MIN_EXPOSURE = 10;

    private static final int LOW_INDEX = RESAMPLES / 10 - 1;
    private static final int HIGH_INDEX = RESAMPLES * 9 / 10 - 1;

    private ForecastMaths() {}

    /**
     * @param tenureMonths whole months since the membership started
     * @return 0 for the first three months, 1 up to a year, 2 for a year or more
     */
    static int band(int tenureMonths) {
        if (tenureMonths < 3) {
            return 0;
        }
        return tenureMonths < 12 ? 1 : 2;
    }

    /**
     * One membership seen for one month: whether it was cancelled in that month.
     *
     * @param planId its plan
     * @param tenureMonths its whole months since it started, at the month's start
     * @param cancelled whether it was cancelled in that month
     */
    record Observation(String planId, int tenureMonths, boolean cancelled) {}

    /**
     * Monthly cancellation rates. A rate observed too thinly is {@code NaN} and falls back to the wider one.
     *
     * @param byPlan each plan's rate per tenure band
     * @param byBand each tenure band's rate over every plan
     * @param overall the rate over every plan and band
     */
    record Rates(Map<String, double[]> byPlan, double[] byBand, double overall) {
        /** @return no cancellations at all */
        static Rates none() {
            return new Rates(Map.of(), new double[] {0, 0, 0}, 0);
        }

        /** @return the rates the observations give, each over at least {@value #MIN_EXPOSURE} observations */
        static Rates estimate(List<Observation> observations) {
            Map<String, int[]> planSeen = new HashMap<>();
            Map<String, int[]> planCancelled = new HashMap<>();
            int[] bandSeen = new int[3];
            int[] bandCancelled = new int[3];
            int cancelled = 0;
            for (Observation observation : observations) {
                int band = band(observation.tenureMonths());
                bandSeen[band]++;
                planSeen.computeIfAbsent(observation.planId(), plan -> new int[3])[band]++;
                if (observation.cancelled()) {
                    bandCancelled[band]++;
                    planCancelled.computeIfAbsent(observation.planId(), plan -> new int[3])[band]++;
                    cancelled++;
                }
            }
            Map<String, double[]> byPlan = new HashMap<>();
            planSeen.forEach((plan, seen) -> {
                int[] gone = planCancelled.getOrDefault(plan, new int[3]);
                double[] rates = new double[3];
                for (int band = 0; band < 3; band++) {
                    rates[band] = ratio(gone[band], seen[band]);
                }
                byPlan.put(plan, rates);
            });
            double[] byBand = new double[3];
            for (int band = 0; band < 3; band++) {
                byBand[band] = ratio(bandCancelled[band], bandSeen[band]);
            }
            double overall = observations.isEmpty() ? 0 : (double) cancelled / observations.size();
            return new Rates(byPlan, byBand, overall);
        }

        private static double ratio(int cancelled, int seen) {
            return seen < MIN_EXPOSURE ? Double.NaN : (double) cancelled / seen;
        }

        /**
         * @param planId the plan, or null for a joiner whose plan is not known
         * @param tenureMonths whole months since it started
         * @return the chance it is cancelled in a month
         */
        double rate(String planId, int tenureMonths) {
            int band = band(tenureMonths);
            if (planId != null) {
                double[] plan = byPlan.get(planId);
                if (plan != null && !Double.isNaN(plan[band])) {
                    return plan[band];
                }
            }
            return Double.isNaN(byBand[band]) ? overall : byBand[band];
        }
    }

    /**
     * Memberships on one plan at one tenure, and what they are scheduled to be charged.
     *
     * @param planId the plan
     * @param tenureMonths whole months since they started, at the forecast's first month
     * @param charges minor units scheduled in each forecast month
     */
    record Cohort(String planId, int tenureMonths, long[] charges) {}

    /**
     * Each full month of billing history, oldest first.
     *
     * @param months the months
     * @param churn cancellations over memberships at the month's start; {@code NaN} with none at the start
     * @param joins members who joined
     * @param packs class-pack and drop-in revenue, in minor units
     */
    record History(List<YearMonth> months, double[] churn, double[] joins, double[] packs) {
        int size() {
            return months.size();
        }
    }

    /**
     * @param months the forecast's months, this month first
     * @param firstMonthShare the share of this month still to come, 0 to 1
     * @param cohorts the running memberships and their schedules
     * @param rates the cancellation rates
     * @param history the months the averages and the range are drawn from
     * @param joinerValue what a joiner brings each month, in minor units
     * @param renewalsOnly a short history: scheduled renewals only, no joiners, packs, cancellations or range
     */
    record Inputs(
            List<YearMonth> months,
            double firstMonthShare,
            List<Cohort> cohorts,
            Rates rates,
            History history,
            long joinerValue,
            boolean renewalsOnly) {}

    /**
     * A location the owner thinks of opening (#9312).
     *
     * @param opensIn its first month
     * @param joinersPerMonth members it adds each month
     * @param monthlyPrice what each pays a month, in minor units
     */
    record NewLocation(YearMonth opensIn, int joinersPerMonth, long monthlyPrice) {}

    /**
     * Changes tried against the base forecast. Percentages are changes: {@code 10} is ten per cent more.
     *
     * @param pricePercent prices from next month
     * @param joinersPercent joiners each month
     * @param cancellationsPercent the cancellation rates
     * @param newLocation a location opening, or null
     */
    record WhatIf(int pricePercent, int joinersPercent, int cancellationsPercent, NewLocation newLocation) {
        static final WhatIf NONE = new WhatIf(0, 0, 0, null);
    }

    /**
     * Revenue expected each month, in minor units, and its range.
     *
     * @param expected from the average rates
     * @param low the 10th percentile, never above {@code expected}
     * @param high the 90th percentile, never below {@code expected}
     */
    record Projection(long[] expected, long[] low, long[] high) {}

    /**
     * @param inputs what the forecast is made from
     * @param whatIf changes to try, or {@link WhatIf#NONE}
     * @return each month's expected revenue and range
     */
    static Projection project(Inputs inputs, WhatIf whatIf) {
        Run run = new Run(inputs, whatIf);
        int months = inputs.months().size();
        double[] base = run.totals(run.ones(), run.baseJoiners(), run.basePacks());
        long[] expected = round(base);
        if (inputs.renewalsOnly() || run.window == 0) {
            return new Projection(expected, expected.clone(), expected.clone());
        }
        double[][] samples = new double[months][RESAMPLES];
        Random random = new Random(SEED);
        for (int sample = 0; sample < RESAMPLES; sample++) {
            double[] multipliers = new double[months];
            double[] joiners = new double[months];
            double[] packs = new double[months];
            // Two stages: redraw the history window first, so the range carries the doubt in the averages
            // themselves, then draw each month from that redraw.
            int[] pool = new int[run.window];
            for (int index = 0; index < pool.length; index++) {
                pool[index] = run.first + random.nextInt(run.window);
            }
            for (int month = 0; month < months; month++) {
                int drawn = pool[random.nextInt(pool.length)];
                multipliers[month] = run.churnMultiplier(drawn, random.nextGaussian());
                joiners[month] = run.joinersFrom(drawn, month, random.nextGaussian());
                packs[month] = Math.max(0, inputs.history().packs()[drawn] + random.nextGaussian() * run.packWidth)
                        * run.share(month);
            }
            double[] totals = run.totals(multipliers, joiners, packs);
            for (int month = 0; month < months; month++) {
                samples[month][sample] = totals[month];
            }
        }
        long[] low = new long[months];
        long[] high = new long[months];
        for (int month = 0; month < months; month++) {
            Arrays.sort(samples[month]);
            low[month] = Math.min(Math.round(samples[month][LOW_INDEX]), expected[month]);
            high[month] = Math.max(Math.round(samples[month][HIGH_INDEX]), expected[month]);
        }
        return new Projection(expected, low, high);
    }

    private static long[] round(double[] values) {
        long[] rounded = new long[values.length];
        for (int index = 0; index < values.length; index++) {
            rounded[index] = Math.round(values[index]);
        }
        return rounded;
    }

    /** One forecast's working state: the averages, the season and the what-if factors. */
    private static final class Run {
        private final Inputs inputs;
        private final WhatIf whatIf;
        private final int first;
        private final int window;
        private final double meanChurn;
        private final double meanJoins;
        private final double meanPacks;
        private final double churnWidth;
        private final double joinWidth;
        private final double packWidth;
        private final double[] season = new double[13];
        private final double price;
        private final double joinFactor;
        private final double cancelFactor;

        Run(Inputs inputs, WhatIf whatIf) {
            this.inputs = inputs;
            this.whatIf = whatIf;
            History history = inputs.history();
            int size = history.size();
            this.window = Math.min(WINDOW, size);
            this.first = size - window;
            double churnSum = 0;
            int churnCount = 0;
            double joinSum = 0;
            double packSum = 0;
            for (int index = first; index < size; index++) {
                if (!Double.isNaN(history.churn()[index])) {
                    churnSum += history.churn()[index];
                    churnCount++;
                }
                joinSum += history.joins()[index];
                packSum += history.packs()[index];
            }
            this.meanChurn = churnCount == 0 ? 0 : churnSum / churnCount;
            this.meanJoins = window == 0 ? 0 : joinSum / window;
            this.meanPacks = window == 0 ? 0 : packSum / window;
            this.churnWidth = width(history.churn(), meanChurn);
            this.joinWidth = width(history.joins(), meanJoins);
            this.packWidth = width(history.packs(), meanPacks);
            Arrays.fill(season, 1.0);
            if (size >= SEASONAL_HISTORY) {
                double[] byMonth = new double[13];
                int[] counted = new int[13];
                double total = 0;
                for (int index = size - SEASONAL_HISTORY; index < size; index++) {
                    int calendar = history.months().get(index).getMonthValue();
                    byMonth[calendar] += history.joins()[index];
                    counted[calendar]++;
                    total += history.joins()[index];
                }
                double average = total / SEASONAL_HISTORY;
                for (int calendar = 1; calendar <= 12; calendar++) {
                    if (average > 0 && counted[calendar] > 0) {
                        season[calendar] = byMonth[calendar] / counted[calendar] / average;
                    }
                }
            }
            this.price = 1 + whatIf.pricePercent() / 100.0;
            this.joinFactor = 1 + whatIf.joinersPercent() / 100.0;
            this.cancelFactor = inputs.renewalsOnly() ? 0 : Math.max(0, 1 + whatIf.cancellationsPercent() / 100.0);
        }

        double share(int month) {
            return month == 0 ? inputs.firstMonthShare() : 1.0;
        }

        double[] ones() {
            double[] ones = new double[inputs.months().size()];
            Arrays.fill(ones, 1.0);
            return ones;
        }

        double[] baseJoiners() {
            double[] joiners = new double[inputs.months().size()];
            if (inputs.renewalsOnly()) {
                return joiners;
            }
            for (int month = 0; month < joiners.length; month++) {
                joiners[month] = meanJoins * seasonOf(month) * joinFactor * share(month);
            }
            return joiners;
        }

        double[] basePacks() {
            double[] packs = new double[inputs.months().size()];
            if (inputs.renewalsOnly()) {
                return packs;
            }
            for (int month = 0; month < packs.length; month++) {
                packs[month] = meanPacks * share(month);
            }
            return packs;
        }

        /**
         * The smoothed bootstrap's kernel width over the window: Silverman's rule, 1.06 times the standard deviation
         * times the count to the power of minus one fifth. Drawing only the months seen would leave a short history's
         * range too narrow; the kernel lets a resample fall between and a little beyond them.
         */
        private double width(double[] values, double mean) {
            double sum = 0;
            int count = 0;
            for (int index = first; index < first + window; index++) {
                if (!Double.isNaN(values[index])) {
                    sum += (values[index] - mean) * (values[index] - mean);
                    count++;
                }
            }
            if (count < 2) {
                return 0;
            }
            return 1.06 * Math.sqrt(sum / (count - 1)) * Math.pow(count, -0.2);
        }

        double churnMultiplier(int drawn, double noise) {
            double churn = inputs.history().churn()[drawn];
            if (meanChurn <= 0 || Double.isNaN(churn)) {
                return 1.0;
            }
            return Math.max(0, churn + noise * churnWidth) / meanChurn;
        }

        /** A drawn month's joiners, taken out of its season and put into the forecast month's. */
        double joinersFrom(int drawn, int month, double noise) {
            int calendar = inputs.history().months().get(drawn).getMonthValue();
            double deseasoned = season[calendar] > 0 ? inputs.history().joins()[drawn] / season[calendar] : meanJoins;
            return Math.max(0, deseasoned + noise * joinWidth) * seasonOf(month) * joinFactor * share(month);
        }

        private double seasonOf(int month) {
            return season[inputs.months().get(month).getMonthValue()];
        }

        private double priceOf(int month) {
            return month == 0 ? 1.0 : price;
        }

        /**
         * @param multipliers each month's cancellation rates against their average; month 0 is not used
         * @param joiners each month's joiners
         * @param packs each month's class-pack revenue
         * @return each month's total
         */
        double[] totals(double[] multipliers, double[] joiners, double[] packs) {
            int months = inputs.months().size();
            double[] totals = new double[months];
            for (Cohort cohort : inputs.cohorts()) {
                renewals(totals, cohort, multipliers);
            }
            double[] priced = new double[months];
            for (int month = 0; month < months; month++) {
                priced[month] = inputs.joinerValue() * priceOf(month);
            }
            joinerStream(totals, joiners, priced, multipliers);
            NewLocation opening = whatIf.newLocation();
            if (opening != null) {
                double[] joining = new double[months];
                double[] price = new double[months];
                for (int month = 0; month < months; month++) {
                    boolean open = !inputs.months().get(month).isBefore(opening.opensIn());
                    joining[month] = open ? opening.joinersPerMonth() * share(month) : 0;
                    price[month] = opening.monthlyPrice();
                }
                joinerStream(totals, joining, price, multipliers);
            }
            for (int month = 0; month < months; month++) {
                totals[month] += packs[month];
            }
            return totals;
        }

        /** A cohort's scheduled charges, each weighted by the chance it is still running. */
        private void renewals(double[] totals, Cohort cohort, double[] multipliers) {
            double survival = 1.0;
            for (int month = 0; month < totals.length; month++) {
                if (month > 0) {
                    survival *= stays(cohort.planId(), cohort.tenureMonths() + month - 1, multipliers[month]);
                }
                if (month < cohort.charges().length) {
                    totals[month] += cohort.charges()[month] * priceOf(month) * survival;
                }
            }
        }

        /**
         * Members joining each month, each paying that month's price from the month they join, and cancelling at a new
         * member's rates.
         */
        private void joinerStream(double[] totals, double[] joining, double[] price, double[] multipliers) {
            for (int joined = 0; joined < totals.length; joined++) {
                double survival = 1.0;
                for (int month = joined; month < totals.length; month++) {
                    if (month > joined) {
                        survival *= stays(null, month - joined - 1, multipliers[month]);
                    }
                    totals[month] += joining[joined] * price[month] * survival;
                }
            }
        }

        private double stays(String planId, int tenureMonths, double multiplier) {
            double rate = inputs.rates().rate(planId, tenureMonths) * cancelFactor * multiplier;
            return 1 - Math.min(1, Math.max(0, rate));
        }
    }
}
