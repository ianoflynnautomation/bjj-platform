package com.bjjeire.api.report;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** The reports' wire shape (spec 010 slice S10). Absent fields are left out of the JSON. */
public final class ReportDtos {
    private ReportDtos() {}

    /**
     * One report over a period and locations.
     *
     * @param report {@code revenue}, {@code retention} or {@code attendance}
     * @param from the first local day
     * @param to the last local day, included
     * @param locationIds the locations the figures cover: those in scope where the report's features are on
     * @param dimension revenue only: what its rows are split by
     * @param rows the figures
     */
    public record ReportDto(
            String report,
            LocalDate from,
            LocalDate to,
            List<String> locationIds,
            String dimension,
            List<ReportRowDto> rows) {}

    /**
     * One figure of a report. Its list is {@code /report/admin/drilldown} with the same metric, dimension, key and
     * currency.
     *
     * @param metric the catalogue metric
     * @param version the rule's version
     * @param dimension what the row is one part of ({@code location}, {@code plan}, {@code item}, {@code method},
     *     {@code joinMonth}); absent for a total
     * @param key the part: a location or plan id, an item or method, a month; absent for a total
     * @param label a location's or plan's name, where it has one
     * @param value the figure: a count, an amount in the minor unit, basis points or days
     * @param count how many records are behind it; its list holds as many
     * @param base the churn rate's memberships at the start
     * @param currency revenue only
     */
    public record ReportRowDto(
            String metric,
            int version,
            String dimension,
            String key,
            String label,
            long value,
            long count,
            Long base,
            String currency) {}

    /**
     * The records behind one report row (FR-081).
     *
     * @param metric the catalogue metric
     * @param version the rule's version, the same as the row's
     * @param count how many records
     * @param total revenue only, when the records hold one currency: their amounts summed, which is the row's value
     * @param currency when one was asked for
     * @param rows the records
     */
    public record ReportDrilldownDto(
            String metric, int version, long count, Long total, String currency, List<ReportRecordDto> rows) {}

    /**
     * One record behind a figure. Which fields are present depends on the metric.
     *
     * @param id a payment, member, membership or attendance id
     * @param label the member's name
     * @param locationId where the record belongs
     * @param memberId the member
     * @param at when it happened: paid, joined or checked in
     * @param on a day: the session day, the day cancelled, the first day, or the last day
     * @param amount revenue: this record's share, in the minor unit
     * @param currency revenue: the payment's currency
     * @param state a member's or membership's state now
     * @param days how long a membership lasted
     */
    public record ReportRecordDto(
            String id,
            String label,
            String locationId,
            String memberId,
            Instant at,
            LocalDate on,
            Long amount,
            String currency,
            String state,
            Long days) {}

    /**
     * A saved report mailed on a schedule.
     *
     * @param lastSentPeriod the last period sent, the Monday of a week or a month
     */
    public record ReportScheduleDto(
            String id,
            String name,
            String report,
            String dimension,
            List<String> locationIds,
            List<String> recipientStaffIds,
            String cadence,
            int day,
            String lastSentPeriod,
            String createdBy,
            Instant createdAt) {}
}
