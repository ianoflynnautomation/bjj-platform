package com.bjjeire.api.metrics;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.GymPayment;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.timetable.ClassSession;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/**
 * The rule behind each {@link Metric}. A figure counts the records this query matches, and its drill-down lists the
 * same records, so the two always agree (FR-081). Weeks start on Monday and months on the 1st, at midnight where the
 * location is.
 */
public final class MetricDefinitions {
    private MetricDefinitions() {}

    /**
     * @param metric the catalogue entry
     * @return the document type its records are
     */
    public static Class<?> source(Metric metric) {
        return switch (metric) {
            case ACTIVE_MEMBERS, NEW_MEMBERS -> Member.class;
            case NEW_TRIALS -> Membership.class;
            case SESSIONS -> ClassSession.class;
            case CHECK_INS -> Attendance.class;
            case REVENUE, FAILED_PAYMENTS -> GymPayment.class;
        };
    }

    /**
     * @param metric the catalogue entry
     * @param window the locations and each zone's day
     * @return the records behind the figure; nothing when the window is empty
     */
    public static Query query(Metric metric, MetricWindow window) {
        return Query.query(criteria(metric, window));
    }

    /**
     * @param metric the catalogue entry
     * @param window the locations and each zone's day
     * @return the filter of {@link #query}, for an aggregation's match stage
     */
    public static Criteria criteria(Metric metric, MetricWindow window) {
        if (window.isEmpty()) {
            return Criteria.where("_id").in(List.of());
        }
        List<Criteria> slices =
                window.slices().stream().map(slice -> criteria(metric, slice)).toList();
        return slices.size() == 1 ? slices.getFirst() : new Criteria().orOperator(slices);
    }

    private static Criteria criteria(Metric metric, MetricWindow.Slice slice) {
        List<String> locations = slice.locationIds();
        LocalDate day = slice.day();
        ZoneId zone = slice.zone();
        LocalDate weekStart = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate monthStart = day.withDayOfMonth(1);
        Instant dayEnd = midnight(day.plusDays(1), zone);
        return switch (metric) {
            case ACTIVE_MEMBERS ->
                Criteria.where("homeLocationId").in(locations).and("state").is(Member.ACTIVE);
            case NEW_MEMBERS ->
                Criteria.where("homeLocationId")
                        .in(locations)
                        .and("state")
                        .ne(Member.DELETED)
                        .and("createdAt")
                        .gte(midnight(weekStart, zone))
                        .lt(dayEnd);
            case NEW_TRIALS ->
                Criteria.where("soldAtLocationId")
                        .in(locations)
                        .and("state")
                        .is(Membership.TRIAL)
                        .and("startsOn")
                        .gte(weekStart)
                        .lte(day);
            case SESSIONS ->
                Criteria.where("locationId")
                        .in(locations)
                        .and("state")
                        .ne(ClassSession.CANCELLED)
                        .and("startsAt")
                        .gte(midnight(day, zone))
                        .lt(dayEnd);
            case CHECK_INS ->
                Criteria.where("locationId").in(locations).and("sessionDate").is(day);
            case REVENUE -> payments(locations, GymPayment.SUCCEEDED, midnight(monthStart, zone), dayEnd);
            case FAILED_PAYMENTS -> payments(locations, GymPayment.FAILED, midnight(monthStart, zone), dayEnd);
        };
    }

    private static Criteria payments(List<String> locations, String status, Instant from, Instant to) {
        return Criteria.where("locationId")
                .in(locations)
                .and("status")
                .is(status)
                .and("at")
                .gte(from)
                .lt(to);
    }

    private static Instant midnight(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toInstant();
    }
}
