package com.bjjeire.api.forecast;

import com.bjjeire.api.organisation.FinancialYearEnd;
import java.time.LocalDate;
import java.util.List;

/** The revenue forecast's wire shape (spec 010 slice S11). Absent fields are left out of the JSON. */
public final class ForecastDtos {
    private ForecastDtos() {}

    /**
     * @param madeOn the day it was made, where the first location in scope is
     * @param financialYearEnd the organisation's year end, 31 December unless the owner set another
     * @param throughMonth the last month forecast, {@code yyyy-MM}
     * @param historyMonths full months of billing history before this month, from the first succeeded payment
     * @param uncertain whether the forecast is uncertain; {@code reasons} says why
     * @param reasons {@code historyShort}: under three months of history, so scheduled renewals only
     * @param locationIds the locations in the totals: in scope, Billing on, with history
     * @param basis what the totals are worked out from
     * @param totals one series per currency over {@code locationIds}
     * @param locations one per location in scope where Billing is on; a location with no history is here only
     * @param whatIf the same totals under the changes tried; absent on a plain read
     */
    public record ForecastDto(
            LocalDate madeOn,
            FinancialYearEnd financialYearEnd,
            String throughMonth,
            int historyMonths,
            boolean uncertain,
            List<String> reasons,
            List<String> locationIds,
            ForecastBasisDto basis,
            List<ForecastSeriesDto> totals,
            List<ForecastLocationDto> locations,
            ForecastWhatIfDto whatIf) {}

    /**
     * @param memberships running memberships with a schedule, whose renewals are projected
     * @param frozen frozen memberships, which bring nothing until they resume
     * @param churnRate the monthly cancellation rate over the history, in basis points
     * @param joinersPerMonth members joining a month, the average over the history, to one decimal
     * @param windowMonths months of history the averages and the range read, at most 12
     */
    public record ForecastBasisDto(
            int memberships, int frozen, int churnRate, double joinersPerMonth, int windowMonths) {}

    /**
     * @param currency the series' currency
     * @param joinerValue what a joiner is expected to bring a month, in minor units
     * @param packsPerMonth class-pack and drop-in revenue a month, the average over the history
     * @param months this month first, to {@code throughMonth}
     */
    public record ForecastSeriesDto(
            String currency, long joinerValue, long packsPerMonth, List<ForecastMonthDto> months) {}

    /**
     * @param month {@code yyyy-MM}
     * @param expected revenue expected, in minor units; this month counts only what is still to come from today
     * @param low the 10th percentile of the range
     * @param high the 90th percentile of the range
     * @param nextYear whether the month is in the next financial year, shown in the last month of this one
     */
    public record ForecastMonthDto(String month, long expected, long low, long high, boolean nextYear) {}

    /**
     * @param locationId the location
     * @param name its name
     * @param currency its currency
     * @param noHistory whether it has no billing before this month: scheduled renewals only, and left out of the totals
     * @param months its own forecast
     */
    public record ForecastLocationDto(
            String locationId, String name, String currency, boolean noHistory, List<ForecastMonthDto> months) {}

    /**
     * @param changes what was tried
     * @param totals the totals under those changes; nothing is saved and billing is untouched
     */
    public record ForecastWhatIfDto(ForecastWhatIfCommand changes, List<ForecastSeriesDto> totals) {}
}
