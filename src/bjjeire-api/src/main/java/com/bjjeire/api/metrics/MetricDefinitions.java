package com.bjjeire.api.metrics;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.memberhealth.HealthRules;
import com.bjjeire.api.memberhealth.MemberHealth;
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
            case ACTIVE_MEMBERS, NEW_MEMBERS, JOINS, RETENTION_BY_JOIN_MONTH -> Member.class;
            case NEW_TRIALS, CANCELLATIONS, ACTIVE_AT_START, CHURN_RATE, MEMBERSHIP_LENGTH -> Membership.class;
            case SESSIONS, AVERAGE_FILL -> ClassSession.class;
            case CHECK_INS, CHECK_INS_BY_HOUR -> Attendance.class;
            case REVENUE, FAILED_PAYMENTS -> Payment.class;
            case MEMBERS_DRIFTING -> MemberHealth.class;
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
            case REVENUE -> payments(locations, Payment.SUCCEEDED, midnight(monthStart, zone), dayEnd);
            case FAILED_PAYMENTS -> payments(locations, Payment.FAILED, midnight(monthStart, zone), dayEnd);
            case MEMBERS_DRIFTING ->
                Criteria.where("locationId").in(locations).and("label").is(HealthRules.DRIFTING);
            default -> throw new IllegalArgumentException(metric.key() + " is read over a period, not for today");
        };
    }

    /**
     * @param metric a catalogue entry read over a period (slice S10)
     * @param period the locations and each zone's first and last day
     * @return the records behind the figure; nothing when the period is empty
     */
    public static Query query(Metric metric, MetricPeriod period) {
        return Query.query(criteria(metric, period));
    }

    /**
     * @param metric a catalogue entry read over a period
     * @param period the locations and each zone's first and last day
     * @return the filter of {@link #query(Metric, MetricPeriod)}
     */
    public static Criteria criteria(Metric metric, MetricPeriod period) {
        if (period.isEmpty()) {
            return Criteria.where("_id").in(List.of());
        }
        List<Criteria> slices =
                period.slices().stream().map(slice -> criteria(metric, slice)).toList();
        return slices.size() == 1 ? slices.getFirst() : new Criteria().orOperator(slices);
    }

    private static Criteria criteria(Metric metric, MetricPeriod.Slice slice) {
        List<String> locations = slice.locationIds();
        LocalDate from = slice.from();
        LocalDate to = slice.to();
        Instant start = midnight(from, slice.zone());
        Instant end = midnight(to.plusDays(1), slice.zone());
        return switch (metric) {
            case REVENUE -> payments(locations, Payment.SUCCEEDED, start, end);
            case FAILED_PAYMENTS -> payments(locations, Payment.FAILED, start, end);
            case CHECK_INS, CHECK_INS_BY_HOUR ->
                Criteria.where("locationId")
                        .in(locations)
                        .and("sessionDate")
                        .gte(from)
                        .lte(to);
            case JOINS, RETENTION_BY_JOIN_MONTH, NEW_MEMBERS ->
                Criteria.where("homeLocationId")
                        .in(locations)
                        .and("state")
                        .ne(Member.DELETED)
                        .and("createdAt")
                        .gte(start)
                        .lt(end);
            case CANCELLATIONS, CHURN_RATE ->
                Criteria.where("soldAtLocationId")
                        .in(locations)
                        .and("cancelledOn")
                        .gte(from)
                        .lte(to);
            case ACTIVE_AT_START ->
                Criteria.where("soldAtLocationId")
                        .in(locations)
                        .and("state")
                        .ne(Membership.TRIAL)
                        .and("startsOn")
                        .lt(from)
                        .andOperator(
                                new Criteria()
                                        .orOperator(
                                                Criteria.where("cancelledOn").is(null),
                                                Criteria.where("cancelledOn").gte(from)),
                                new Criteria()
                                        .orOperator(
                                                Criteria.where("endsOn").is(null),
                                                Criteria.where("endsOn").gte(from)),
                                // A finished membership with no day at all (cancelled before slice S10 stored one,
                                // and nothing dated it since) is not live in any period.
                                new Criteria()
                                        .orOperator(
                                                Criteria.where("state").nin(Membership.CANCELLED, Membership.ENDED),
                                                Criteria.where("cancelledOn").ne(null),
                                                Criteria.where("endsOn").ne(null)));
            case MEMBERSHIP_LENGTH ->
                Criteria.where("soldAtLocationId")
                        .in(locations)
                        .orOperator(
                                Criteria.where("state")
                                        .is(Membership.ENDED)
                                        .and("endsOn")
                                        .gte(from)
                                        .lte(to),
                                Criteria.where("state")
                                        .is(Membership.CANCELLED)
                                        .and("cancelledOn")
                                        .ne(null)
                                        .and("endsOn")
                                        .gte(from)
                                        .lte(to),
                                Criteria.where("state")
                                        .is(Membership.CANCELLED)
                                        .and("endsOn")
                                        .is(null)
                                        .and("cancelledOn")
                                        .gte(from)
                                        .lte(to));
            case SESSIONS, AVERAGE_FILL ->
                Criteria.where("locationId")
                        .in(locations)
                        .and("state")
                        .ne(ClassSession.CANCELLED)
                        .and("startsAt")
                        .gte(start)
                        .lt(end);
            case ACTIVE_MEMBERS, NEW_TRIALS, MEMBERS_DRIFTING ->
                throw new IllegalArgumentException(metric.key() + " is read for today, not over a period");
        };
    }

    /**
     * @param membership a membership that ended or was cancelled
     * @return its last day: {@code endsOn}, else the day it was cancelled
     */
    public static LocalDate lastDay(Membership membership) {
        return membership.getEndsOn() != null ? membership.getEndsOn() : membership.getCancelledOn();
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
