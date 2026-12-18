package com.bjjeire.api.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** The today screen's wire shape (spec 010 slice S5). A figure whose feature is off is left out, never zero. */
public final class GymDashboardDtos {
    private GymDashboardDtos() {}

    /**
     * Where the gym stands today.
     *
     * @param day today, where the caller's first location is
     * @param locationIds the locations the figures cover: the caller's, or the one asked for
     * @param figures one per catalogue metric whose feature is on somewhere in scope; revenue once per currency
     * @param sessions today's sessions, absent when the timetable is off everywhere in scope
     * @param checkInTrend check-ins on each of the last seven days, from the daily rollups; absent with Attendance off
     */
    public record GymDashboardDto(
            LocalDate day,
            List<String> locationIds,
            List<DashboardFigureDto> figures,
            List<DashboardRowDto> sessions,
            List<DashboardTrendPointDto> checkInTrend) {}

    /**
     * One figure.
     *
     * @param key the catalogue metric, and the drill-down route's last segment
     * @param version the rule's version
     * @param value a count, or for revenue an amount in the currency's minor unit
     * @param currency revenue only
     * @param previous revenue only: last month's whole amount
     */
    public record DashboardFigureDto(String key, int version, long value, String currency, Long previous) {}

    /**
     * The records behind one figure (FR-081).
     *
     * @param key the catalogue metric
     * @param version the rule's version, the same as the figure's
     * @param count how many rows
     * @param total money figures only: the rows' amounts summed, which is the figure
     * @param currency when the caller asked for one currency
     * @param rows the records
     */
    public record DashboardDrilldownDto(
            String key, int version, long count, Long total, String currency, List<DashboardRowDto> rows) {}

    /**
     * One record behind a figure. Which fields are present depends on the figure.
     *
     * @param id the record's id: a member, membership, session, attendance or payment
     * @param label the member's or the class's name
     * @param locationId where the record belongs
     * @param memberId the member, for a membership, check-in or payment
     * @param at when it happened: joined, checked in or paid
     * @param on the day a trial started
     * @param startsAt a session's start
     * @param endsAt a session's end
     * @param capacity a session's places, when it has a limit
     * @param booked a session's bookings; only where Booking is on
     * @param checkIns a session's check-ins; only where Attendance is on
     * @param amount a payment's amount in the minor unit
     * @param currency a payment's currency
     */
    public record DashboardRowDto(
            String id,
            String label,
            String locationId,
            String memberId,
            Instant at,
            LocalDate on,
            Instant startsAt,
            Instant endsAt,
            Integer capacity,
            Integer booked,
            Long checkIns,
            Long amount,
            String currency) {}

    /**
     * @param day a local day
     * @param value check-ins that day
     */
    public record DashboardTrendPointDto(LocalDate day, long value) {}
}
