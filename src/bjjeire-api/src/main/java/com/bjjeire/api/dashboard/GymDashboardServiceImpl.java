package com.bjjeire.api.dashboard;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardDrilldownDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardFigureDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardRowDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardTrendPointDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.GymDashboardDto;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.memberhealth.MemberHealth;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.metrics.Metric;
import com.bjjeire.api.metrics.MetricWindow;
import com.bjjeire.api.metrics.Metrics;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Builds the today screen from the metric catalogue only (ADR-0034). A figure appears when its feature is on at one of
 * the locations in scope, and counts only those locations. Money figures need {@code MONEY_FIGURES} (FR-089).
 */
@Service
@Profile("!seeder")
public class GymDashboardServiceImpl implements GymDashboardService {
    private static final List<Metric> COUNTS =
            List.of(Metric.SESSIONS, Metric.CHECK_INS, Metric.ACTIVE_MEMBERS, Metric.NEW_MEMBERS, Metric.NEW_TRIALS);
    private static final int TREND_DAYS = 7;

    private final MongoTemplate mongoTemplate;
    private final Metrics metrics;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public GymDashboardServiceImpl(
            MongoTemplate mongoTemplate,
            Metrics metrics,
            FeatureFlagService featureFlags,
            LocationGuard locationGuard,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.metrics = metrics;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    @Override
    public GymDashboardDto dashboard(String locationId) {
        List<String> scope = scope(locationId);
        List<DashboardFigureDto> figures = new ArrayList<>();
        for (Metric metric : COUNTS) {
            MetricWindow window = metrics.today(metric, scope);
            if (!window.isEmpty()) {
                figures.add(new DashboardFigureDto(
                        metric.key(), metric.version(), metrics.count(metric, window), null, null));
            }
        }
        if (seesMoney()) {
            figures.addAll(moneyFigures(scope));
        }
        if (seesInsights()) {
            MetricWindow drifting = metrics.today(Metric.MEMBERS_DRIFTING, scope);
            if (!drifting.isEmpty()) {
                figures.add(new DashboardFigureDto(
                        Metric.MEMBERS_DRIFTING.key(),
                        Metric.MEMBERS_DRIFTING.version(),
                        metrics.count(Metric.MEMBERS_DRIFTING, drifting),
                        null,
                        null));
            }
        }
        MetricWindow sessions = metrics.today(Metric.SESSIONS, scope);
        MetricWindow checkIns = metrics.today(Metric.CHECK_INS, scope);
        return new GymDashboardDto(
                today(scope),
                scope,
                figures,
                sessions.isEmpty() ? null : sessionRows(sessions),
                checkIns.isEmpty() ? null : trend(checkIns));
    }

    @Override
    public DashboardDrilldownDto drilldown(String key, String locationId, String currency, boolean previous) {
        Metric metric = Metric.fromKey(key).filter(Metric::today).orElseThrow(ApiProblems::notFound);
        requireMaySee(metric);
        MetricWindow window = metrics.today(metric, scope(locationId));
        if (window.isEmpty()) {
            throw ApiProblems.notFound();
        }
        if (metric.money() && previous) {
            window = window.previousMonth();
        }
        List<DashboardRowDto> rows = rows(metric, window);
        if (metric.money() && currency != null) {
            rows = rows.stream().filter(row -> currency.equals(row.currency())).toList();
        }
        // A total adds one currency only: with several in the list and none asked for, it is left out.
        boolean oneCurrency =
                rows.stream().map(DashboardRowDto::currency).distinct().count() <= 1;
        Long total = metric == Metric.REVENUE && oneCurrency
                ? rows.stream()
                        .mapToLong(row -> row.amount() == null ? 0 : row.amount())
                        .sum()
                : null;
        return new DashboardDrilldownDto(metric.key(), metric.version(), rows.size(), total, currency, rows);
    }

    // --- scope ---

    /** The named location, or every open location the caller reaches. */
    private List<String> scope(String locationId) {
        Set<String> open = featureFlags.locations().keySet();
        if (locationId != null) {
            // Unknown or closed is 404 for everyone, ahead of the location check (insights.md, "Who sees what").
            if (!open.contains(locationId)) {
                throw ApiProblems.notFound();
            }
            locationGuard.requireReach(locationId);
            return List.of(locationId);
        }
        Optional<Set<String>> reachable = locationGuard.reachable();
        return open.stream()
                .filter(id -> reachable.isEmpty() || reachable.get().contains(id))
                .toList();
    }

    private LocalDate today(List<String> scope) {
        ZoneId zone = scope.isEmpty() ? ZoneId.of("Europe/Dublin") : locationGuard.zoneOf(scope.getFirst());
        return LocalDate.now(clock.withZone(zone));
    }

    /** Money figures need {@code MONEY_FIGURES}; members drifting need {@code INSIGHTS_VIEW}. Else 403 role. */
    private static void requireMaySee(Metric metric) {
        if (metric.money() && !seesMoney()) {
            throw ApiProblems.forbiddenRole("Your role does not see money figures.");
        }
        if (metric == Metric.MEMBERS_DRIFTING && !seesInsights()) {
            throw ApiProblems.forbiddenRole("Your role does not see member insights.");
        }
    }

    /** Members drifting are a health label: only roles with {@code INSIGHTS_VIEW} see them (slice S12). */
    private static boolean seesInsights() {
        return StaffAccess.current()
                .map(access -> StaffPermission.INSIGHTS_VIEW.permits(access.role()))
                .orElse(false);
    }

    private static boolean seesMoney() {
        return StaffAccess.current()
                .map(access -> StaffPermission.MONEY_FIGURES.permits(access.role()))
                .orElse(false);
    }

    // --- figures ---

    /** Revenue this month against last month, once per currency the locations use, and failed payments. */
    private List<DashboardFigureDto> moneyFigures(List<String> scope) {
        MetricWindow revenue = metrics.today(Metric.REVENUE, scope);
        if (revenue.isEmpty()) {
            return List.of();
        }
        Map<String, Long> thisMonth = metrics.amountByCurrency(Metric.REVENUE, revenue);
        Map<String, Long> lastMonth = metrics.amountByCurrency(Metric.REVENUE, revenue.previousMonth());
        Set<String> currencies = new TreeSet<>(currencies(revenue.locationIds()));
        currencies.addAll(thisMonth.keySet());
        currencies.addAll(lastMonth.keySet());
        List<DashboardFigureDto> figures = new ArrayList<>();
        for (String currency : currencies) {
            figures.add(new DashboardFigureDto(
                    Metric.REVENUE.key(),
                    Metric.REVENUE.version(),
                    thisMonth.getOrDefault(currency, 0L),
                    currency,
                    lastMonth.getOrDefault(currency, 0L)));
        }
        MetricWindow failed = metrics.today(Metric.FAILED_PAYMENTS, scope);
        figures.add(new DashboardFigureDto(
                Metric.FAILED_PAYMENTS.key(),
                Metric.FAILED_PAYMENTS.version(),
                metrics.count(Metric.FAILED_PAYMENTS, failed),
                null,
                null));
        return figures;
    }

    private Set<String> currencies(List<String> locationIds) {
        return mongoTemplate
                .find(Query.query(Criteria.where("_id").in(locationIds)), OrganisationLocation.class)
                .stream()
                .map(OrganisationLocation::getCurrency)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    /**
     * Seven days ending on each location's own today, added up by how many days ago they were. The days are labelled
     * with the first zone's dates.
     */
    private List<DashboardTrendPointDto> trend(MetricWindow checkIns) {
        long[] values = new long[TREND_DAYS];
        for (MetricWindow.Slice slice : checkIns.slices()) {
            List<Long> daily = List.copyOf(metrics.dailyTotals(
                            Metric.CHECK_INS, slice.locationIds(), slice.day().minusDays(TREND_DAYS - 1L), slice.day())
                    .values());
            for (int i = 0; i < TREND_DAYS; i++) {
                values[i] += daily.get(i);
            }
        }
        LocalDate last = checkIns.slices().getFirst().day();
        List<DashboardTrendPointDto> points = new ArrayList<>(TREND_DAYS);
        for (int i = 0; i < TREND_DAYS; i++) {
            points.add(new DashboardTrendPointDto(last.minusDays(TREND_DAYS - 1L - i), values[i]));
        }
        return points;
    }

    // --- rows ---

    private List<DashboardRowDto> rows(Metric metric, MetricWindow window) {
        List<?> records = metrics.records(metric, window);
        return switch (metric) {
            case ACTIVE_MEMBERS, NEW_MEMBERS -> memberRows(cast(records, Member.class));
            case NEW_TRIALS -> trialRows(cast(records, Membership.class));
            case SESSIONS -> sessionRows(window);
            case CHECK_INS -> checkInRows(cast(records, Attendance.class));
            case REVENUE, FAILED_PAYMENTS -> paymentRows(cast(records, Payment.class));
            case MEMBERS_DRIFTING -> driftingRows(cast(records, MemberHealth.class));
            default -> throw ApiProblems.notFound();
        };
    }

    private static List<DashboardRowDto> memberRows(List<Member> members) {
        return members.stream()
                .sorted(Comparator.comparing(Member::getName, Comparator.nullsLast(String::compareTo)))
                .map(member -> new DashboardRowDto(
                        member.getId(),
                        member.getName(),
                        member.getHomeLocationId(),
                        member.getId(),
                        member.getCreatedAt(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null))
                .toList();
    }

    private List<DashboardRowDto> driftingRows(List<MemberHealth> drifting) {
        Map<String, String> names =
                memberNames(drifting.stream().map(MemberHealth::getMemberId).toList());
        return drifting.stream()
                .map(health -> new DashboardRowDto(
                        health.getMemberId(),
                        names.get(health.getMemberId()),
                        health.getLocationId(),
                        health.getMemberId(),
                        null,
                        health.getComputedOn(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null))
                .sorted(Comparator.comparing(DashboardRowDto::label, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    private List<DashboardRowDto> trialRows(List<Membership> trials) {
        Map<String, String> names =
                memberNames(trials.stream().map(Membership::getMemberId).toList());
        return trials.stream()
                .sorted(Comparator.comparing(Membership::getStartsOn, Comparator.nullsLast(LocalDate::compareTo)))
                .map(trial -> new DashboardRowDto(
                        trial.getId(),
                        names.get(trial.getMemberId()),
                        trial.getSoldAtLocationId(),
                        trial.getMemberId(),
                        null,
                        trial.getStartsOn(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null))
                .toList();
    }

    private List<DashboardRowDto> checkInRows(List<Attendance> attendance) {
        Map<String, String> names =
                memberNames(attendance.stream().map(Attendance::getMemberId).toList());
        return attendance.stream()
                .sorted(Comparator.comparing(Attendance::getAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(row -> new DashboardRowDto(
                        row.getId(),
                        names.get(row.getMemberId()),
                        row.getLocationId(),
                        row.getMemberId(),
                        row.getAt(),
                        row.getSessionDate(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null))
                .toList();
    }

    private List<DashboardRowDto> paymentRows(List<Payment> payments) {
        Map<String, String> names =
                memberNames(payments.stream().map(Payment::getMemberId).toList());
        return payments.stream()
                .sorted(Comparator.comparing(Payment::getAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(payment -> new DashboardRowDto(
                        payment.getId(),
                        names.get(payment.getMemberId()),
                        payment.getLocationId(),
                        payment.getMemberId(),
                        payment.getAt(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        (long) payment.getAmount(),
                        payment.getCurrency()))
                .toList();
    }

    /**
     * Today's sessions with their class name. Check-ins come from the check-in metric's own records, and only where
     * Attendance is on; bookings only where Booking is on.
     */
    private List<DashboardRowDto> sessionRows(MetricWindow window) {
        List<ClassSession> sessions = cast(metrics.records(Metric.SESSIONS, window), ClassSession.class);
        Map<String, String> classNames = classNames(sessions);
        MetricWindow attendance = metrics.today(Metric.CHECK_INS, window.locationIds());
        Set<String> attendanceOn = Set.copyOf(attendance.locationIds());
        Map<String, Long> checkIns = attendance.isEmpty()
                ? Map.of()
                : cast(metrics.records(Metric.CHECK_INS, attendance), Attendance.class).stream()
                        .filter(row -> row.getSessionId() != null)
                        .collect(Collectors.groupingBy(Attendance::getSessionId, Collectors.counting()));
        Map<String, Map<String, Boolean>> flags = featureFlags.locations();
        return sessions.stream()
                .sorted(Comparator.comparing(ClassSession::getStartsAt).thenComparing(ClassSession::getId))
                .map(session -> new DashboardRowDto(
                        session.getId(),
                        classNames.get(session.getClassId()),
                        session.getLocationId(),
                        null,
                        null,
                        null,
                        session.getStartsAt(),
                        session.getEndsAt(),
                        session.getCapacity(),
                        on(flags, session.getLocationId(), FeatureFlag.BOOKING) ? session.getBooked() : null,
                        attendanceOn.contains(session.getLocationId())
                                ? checkIns.getOrDefault(session.getId(), 0L)
                                : null,
                        null,
                        null))
                .toList();
    }

    private static boolean on(Map<String, Map<String, Boolean>> flags, String locationId, FeatureFlag flag) {
        Map<String, Boolean> at = flags.get(locationId);
        return at != null && Boolean.TRUE.equals(at.get(flag.wireName()));
    }

    private Map<String, String> classNames(List<ClassSession> sessions) {
        Set<String> ids = sessions.stream().map(ClassSession::getClassId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), TimetableClass.class).stream()
                .collect(Collectors.toMap(TimetableClass::getId, TimetableClass::getName));
    }

    private Map<String, String> memberNames(Collection<String> memberIds) {
        Set<String> ids = memberIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        Query query = Query.query(Criteria.where("_id").in(ids));
        query.fields().include("name");
        Map<String, String> names = new HashMap<>();
        for (Member member : mongoTemplate.find(query, Member.class)) {
            if (member.getName() != null) {
                names.put(member.getId(), member.getName());
            }
        }
        return names;
    }

    private static <T> List<T> cast(List<?> records, Class<T> type) {
        return records.stream().map(type::cast).toList();
    }
}
