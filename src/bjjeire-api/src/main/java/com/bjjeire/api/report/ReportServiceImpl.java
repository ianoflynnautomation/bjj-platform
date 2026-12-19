package com.bjjeire.api.report;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.MailAttachment;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.metrics.Metric;
import com.bjjeire.api.metrics.MetricDefinitions;
import com.bjjeire.api.metrics.MetricMaths;
import com.bjjeire.api.metrics.MetricPeriod;
import com.bjjeire.api.metrics.Metrics;
import com.bjjeire.api.metrics.RevenuePart;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.report.ReportDtos.ReportDrilldownDto;
import com.bjjeire.api.report.ReportDtos.ReportDto;
import com.bjjeire.api.report.ReportDtos.ReportRecordDto;
import com.bjjeire.api.report.ReportDtos.ReportRowDto;
import com.bjjeire.api.report.ReportDtos.ReportScheduleDto;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.staff.StaffLoginState;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reports from the metric catalogue only (ADR-0034): every figure is a catalogue rule, and its list reads the same
 * rule, so the counts match (FR-081). Roles and locations come from a {@link ReportScope}: the caller's for a request,
 * each recipient's at send time for a schedule (FR-089).
 */
@Slf4j
@Service
@Profile("!seeder")
public class ReportServiceImpl implements ReportService {
    static final String REVENUE = "revenue";
    static final String RETENTION = "retention";
    static final String ATTENDANCE = "attendance";
    static final String JOIN_MONTH = "joinMonth";
    static final int MAX_DAYS = 366;
    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Europe/Dublin");
    private static final Set<String> REPORTS = Set.of(REVENUE, RETENTION, ATTENDANCE);
    private static final Set<Metric> REPORT_METRICS = Set.of(
            Metric.REVENUE,
            Metric.JOINS,
            Metric.CANCELLATIONS,
            Metric.ACTIVE_AT_START,
            Metric.CHURN_RATE,
            Metric.MEMBERSHIP_LENGTH,
            Metric.RETENTION_BY_JOIN_MONTH,
            Metric.CHECK_INS);

    private final MongoTemplate mongoTemplate;
    private final Metrics metrics;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final ReportMailSender mailSender;
    private final Clock clock;

    /** Wires the collaborators. */
    public ReportServiceImpl(
            MongoTemplate mongoTemplate,
            Metrics metrics,
            FeatureFlagService featureFlags,
            LocationGuard locationGuard,
            ReportMailSender mailSender,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.metrics = metrics;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.mailSender = mailSender;
        this.clock = clock;
    }

    // --- reports ---

    @Override
    public ReportDto report(String report, LocalDate from, LocalDate to, List<String> locationIds, String dimension) {
        ReportScope scope = callerScope();
        return build(report, from, to, scopeFor(scope, locationIds), dimension, scope);
    }

    private ReportDto build(
            String report, LocalDate from, LocalDate to, List<String> locations, String dimension, ReportScope scope) {
        if (!REPORTS.contains(report)) {
            throw ApiProblems.notFound();
        }
        requirePeriod(from, to);
        return switch (report) {
            case REVENUE -> revenue(from, to, locations, revenueDimension(dimension), scope);
            case RETENTION -> retention(from, to, locations);
            default -> attendance(from, to, locations);
        };
    }

    private ReportDto revenue(
            LocalDate from, LocalDate to, List<String> locations, String dimension, ReportScope scope) {
        requireMoney(scope);
        MetricPeriod period = present(metrics.period(Metric.REVENUE, locations, from, to));
        List<RevenuePart> parts = metrics.revenueParts(period);
        Map<String, String> labels = labels(dimension, parts);
        List<ReportRowDto> rows = new ArrayList<>();
        Map<String, List<RevenuePart>> byCurrency =
                new TreeMap<>(parts.stream().collect(Collectors.groupingBy(RevenuePart::currency)));
        for (Map.Entry<String, List<RevenuePart>> currency : byCurrency.entrySet()) {
            rows.add(revenueRow(null, null, null, currency.getValue(), currency.getKey()));
        }
        for (Map.Entry<String, List<RevenuePart>> currency : byCurrency.entrySet()) {
            Map<String, List<RevenuePart>> byKey = new TreeMap<>(
                    currency.getValue().stream().collect(Collectors.groupingBy(part -> part.key(dimension))));
            byKey.entrySet().stream()
                    .map(entry -> revenueRow(
                            dimension, entry.getKey(), labels.get(entry.getKey()), entry.getValue(), currency.getKey()))
                    .sorted(Comparator.comparingLong(ReportRowDto::value)
                            .reversed()
                            .thenComparing(ReportRowDto::key))
                    .forEach(rows::add);
        }
        return new ReportDto(REVENUE, from, to, period.locationIds(), dimension, rows);
    }

    private static ReportRowDto revenueRow(
            String dimension, String key, String label, List<RevenuePart> parts, String currency) {
        long total = parts.stream().mapToLong(RevenuePart::amount).sum();
        return new ReportRowDto(
                Metric.REVENUE.key(),
                Metric.REVENUE.version(),
                dimension,
                key,
                label,
                total,
                parts.size(),
                null,
                currency);
    }

    private ReportDto retention(LocalDate from, LocalDate to, List<String> locations) {
        MetricPeriod period = present(metrics.period(Metric.JOINS, locations, from, to));
        long cancellations = metrics.count(Metric.CANCELLATIONS, period);
        long atStart = metrics.count(Metric.ACTIVE_AT_START, period);
        List<Long> stays = memberships(metrics.records(Metric.MEMBERSHIP_LENGTH, period)).stream()
                .map(ReportServiceImpl::days)
                .toList();
        List<ReportRowDto> rows = new ArrayList<>();
        rows.add(count(Metric.JOINS, metrics.count(Metric.JOINS, period)));
        rows.add(count(Metric.CANCELLATIONS, cancellations));
        rows.add(count(Metric.ACTIVE_AT_START, atStart));
        rows.add(new ReportRowDto(
                Metric.CHURN_RATE.key(),
                Metric.CHURN_RATE.version(),
                null,
                null,
                null,
                MetricMaths.churnBasisPoints(cancellations, atStart),
                cancellations,
                atStart,
                null));
        rows.add(new ReportRowDto(
                Metric.MEMBERSHIP_LENGTH.key(),
                Metric.MEMBERSHIP_LENGTH.version(),
                null,
                null,
                null,
                MetricMaths.averageDays(stays),
                stays.size(),
                null,
                null));
        Map<String, List<Member>> cohorts =
                new TreeMap<>(members(metrics.records(Metric.RETENTION_BY_JOIN_MONTH, period)).stream()
                        .collect(Collectors.groupingBy(this::joinMonth)));
        cohorts.forEach((month, joined) -> rows.add(new ReportRowDto(
                Metric.RETENTION_BY_JOIN_MONTH.key(),
                Metric.RETENTION_BY_JOIN_MONTH.version(),
                JOIN_MONTH,
                month,
                null,
                joined.stream()
                        .filter(member -> Member.ACTIVE.equals(member.getState()))
                        .count(),
                joined.size(),
                null,
                null)));
        return new ReportDto(RETENTION, from, to, period.locationIds(), null, rows);
    }

    private ReportDto attendance(LocalDate from, LocalDate to, List<String> locations) {
        MetricPeriod period = present(metrics.period(Metric.CHECK_INS, locations, from, to));
        Map<String, String> names = locationNames(period.locationIds());
        List<ReportRowDto> rows = new ArrayList<>();
        rows.add(count(Metric.CHECK_INS, metrics.count(Metric.CHECK_INS, period)));
        for (String locationId : period.locationIds()) {
            long checkIns = metrics.count(Metric.CHECK_INS, period.at(locationId));
            rows.add(new ReportRowDto(
                    Metric.CHECK_INS.key(),
                    Metric.CHECK_INS.version(),
                    RevenuePart.LOCATION,
                    locationId,
                    names.get(locationId),
                    checkIns,
                    checkIns,
                    null,
                    null));
        }
        return new ReportDto(ATTENDANCE, from, to, period.locationIds(), null, rows);
    }

    private static ReportRowDto count(Metric metric, long value) {
        return new ReportRowDto(metric.key(), metric.version(), null, null, null, value, value, null, null);
    }

    // --- drill-down ---

    @Override
    public ReportDrilldownDto drilldown(
            String metricKey,
            LocalDate from,
            LocalDate to,
            List<String> locationIds,
            String dimension,
            String key,
            String currency) {
        Metric metric =
                Metric.fromKey(metricKey).filter(REPORT_METRICS::contains).orElseThrow(ApiProblems::notFound);
        ReportScope scope = callerScope();
        List<String> locations = scopeFor(scope, locationIds);
        requirePeriod(from, to);
        if (metric.money()) {
            requireMoney(scope);
        }
        MetricPeriod period = present(metrics.period(metric, locations, from, to));
        if (metric == Metric.REVENUE) {
            return revenueRecords(period, dimension, key, currency);
        }
        if (metric == Metric.CHECK_INS && key != null) {
            period = period.at(key);
        }
        List<ReportRecordDto> rows = switch (metric) {
            case JOINS, RETENTION_BY_JOIN_MONTH ->
                memberRecords(members(metrics.records(metric, period)).stream()
                        .filter(member -> metric != Metric.RETENTION_BY_JOIN_MONTH
                                || key == null
                                || key.equals(joinMonth(member)))
                        .toList());
            case CHECK_INS -> attendanceRecords(attendance(metrics.records(metric, period)));
            default -> membershipRecords(metric, memberships(metrics.records(metric, period)));
        };
        return new ReportDrilldownDto(metric.key(), metric.version(), rows.size(), null, null, rows);
    }

    private ReportDrilldownDto revenueRecords(MetricPeriod period, String dimension, String key, String currency) {
        String by = dimension == null ? null : revenueDimension(dimension);
        List<RevenuePart> parts = metrics.revenueParts(period).stream()
                .filter(part -> currency == null || currency.equals(part.currency()))
                .filter(part -> by == null || key == null || key.equals(part.key(by)))
                .sorted(Comparator.comparing(RevenuePart::at, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(RevenuePart::paymentId))
                .toList();
        Map<String, String> names =
                memberNames(parts.stream().map(RevenuePart::memberId).toList());
        List<ReportRecordDto> rows = parts.stream()
                .map(part -> new ReportRecordDto(
                        part.paymentId(),
                        names.get(part.memberId()),
                        part.locationId(),
                        part.memberId(),
                        part.at(),
                        null,
                        part.amount(),
                        part.currency(),
                        null,
                        null))
                .toList();
        boolean oneCurrency =
                parts.stream().map(RevenuePart::currency).distinct().count() <= 1;
        Long total = oneCurrency ? parts.stream().mapToLong(RevenuePart::amount).sum() : null;
        return new ReportDrilldownDto(
                Metric.REVENUE.key(), Metric.REVENUE.version(), rows.size(), total, currency, rows);
    }

    private static List<ReportRecordDto> memberRecords(List<Member> members) {
        return members.stream()
                .sorted(Comparator.comparing(Member::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(member -> new ReportRecordDto(
                        member.getId(),
                        member.getName(),
                        member.getHomeLocationId(),
                        member.getId(),
                        member.getCreatedAt(),
                        null,
                        null,
                        null,
                        member.getState(),
                        null))
                .toList();
    }

    private List<ReportRecordDto> membershipRecords(Metric metric, List<Membership> memberships) {
        Map<String, String> names =
                memberNames(memberships.stream().map(Membership::getMemberId).toList());
        return memberships.stream()
                .sorted(Comparator.comparing(Membership::getStartsOn, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(membership -> new ReportRecordDto(
                        membership.getId(),
                        names.get(membership.getMemberId()),
                        membership.getSoldAtLocationId(),
                        membership.getMemberId(),
                        null,
                        switch (metric) {
                            case CANCELLATIONS, CHURN_RATE -> membership.getCancelledOn();
                            case MEMBERSHIP_LENGTH -> MetricDefinitions.lastDay(membership);
                            default -> membership.getStartsOn();
                        },
                        null,
                        null,
                        membership.getState(),
                        metric == Metric.MEMBERSHIP_LENGTH ? days(membership) : null))
                .toList();
    }

    private List<ReportRecordDto> attendanceRecords(List<Attendance> attendance) {
        Map<String, String> names =
                memberNames(attendance.stream().map(Attendance::getMemberId).toList());
        return attendance.stream()
                .sorted(Comparator.comparing(Attendance::getAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(row -> new ReportRecordDto(
                        row.getId(),
                        names.get(row.getMemberId()),
                        row.getLocationId(),
                        row.getMemberId(),
                        row.getAt(),
                        row.getSessionDate(),
                        null,
                        null,
                        null,
                        null))
                .toList();
    }

    // --- schedules ---

    @Override
    public List<ReportScheduleDto> schedules() {
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        return visible(access).stream().map(ReportServiceImpl::toDto).toList();
    }

    @Override
    public ReportScheduleDto saveSchedule(ReportScheduleCommand command) {
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        ReportScope scope = new ReportScope(access.role(), access.locationIds());
        String report = command.report();
        if (!REPORTS.contains(report)) {
            throw ApiProblems.validation("Report", "Choose revenue, retention or attendance.", "REPORT_UNKNOWN");
        }
        String dimension = REVENUE.equals(report) ? revenueDimension(command.dimension()) : null;
        if (REVENUE.equals(report)) {
            requireMoney(scope);
        }
        String cadence = command.cadence();
        if (!ReportSchedule.WEEKLY.equals(cadence) && !ReportSchedule.MONTHLY.equals(cadence)) {
            throw ApiProblems.validation("Cadence", "Choose weekly or monthly.", "CADENCE_UNKNOWN");
        }
        if (ReportSchedule.WEEKLY.equals(cadence) && command.day() > 7) {
            throw ApiProblems.validation("Day", "A weekly report goes on a weekday, 1 to 7.", "DAY_INVALID");
        }
        List<String> locations = scheduleLocations(scope, command.locationIds());
        List<String> recipients = recipients(command.recipientStaffIds());
        if (!access.everyLocation() && !List.of(creator(access)).equals(recipients)) {
            // A manager schedules a report to themselves; an owner chooses who receives it (#9293).
            throw ApiProblems.forbiddenRole("A manager can schedule a report only to themselves.");
        }
        ReportSchedule schedule = ReportSchedule.builder()
                .name(command.name().trim())
                .report(report)
                .dimension(dimension)
                .locationIds(new ArrayList<>(locations))
                .recipientStaffIds(new ArrayList<>(recipients))
                .cadence(cadence)
                .day(command.day())
                .createdBy(creator(access))
                .createdAt(clock.instant())
                .build();
        return toDto(mongoTemplate.insert(schedule));
    }

    private List<String> scheduleLocations(ReportScope scope, List<String> locationIds) {
        List<String> locations = locationIds == null
                ? List.of()
                : locationIds.stream().distinct().sorted().toList();
        Set<String> open = featureFlags.locations().keySet();
        for (String locationId : locations) {
            if (!open.contains(locationId)) {
                throw ApiProblems.validation("LocationIds", "Choose open locations.", "LOCATION_UNKNOWN");
            }
            if (!scope.reaches(locationId)) {
                throw ApiProblems.forbiddenLocation();
            }
        }
        return locations;
    }

    private List<String> recipients(List<String> staffIds) {
        List<String> recipients = staffIds.stream().distinct().toList();
        long active = mongoTemplate.count(
                Query.query(Criteria.where("_id")
                        .in(recipients)
                        .and("state")
                        .is(StaffLoginState.ACTIVE)
                        .and("email")
                        .ne(null)),
                StaffLogin.class);
        if (active != recipients.size()) {
            throw ApiProblems.validation(
                    "RecipientStaffIds", "Choose active staff with an email address.", "RECIPIENT_INVALID");
        }
        return recipients;
    }

    @Override
    public void deleteSchedule(String id) {
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        ReportSchedule schedule = visible(access).stream()
                .filter(candidate -> candidate.getId().equals(id))
                .findFirst()
                .orElseThrow(ApiProblems::notFound);
        mongoTemplate.remove(schedule);
    }

    private List<ReportSchedule> visible(StaffAccess access) {
        Query query = access.everyLocation()
                ? new Query()
                : Query.query(Criteria.where("createdBy").is(creator(access)));
        return mongoTemplate.find(
                query.with(org.springframework.data.domain.Sort.by("createdAt")), ReportSchedule.class);
    }

    private static String creator(StaffAccess access) {
        return access.staffLoginId() != null ? access.staffLoginId() : access.subject();
    }

    @Override
    public void sendDue(LocalDate today) {
        for (ReportSchedule schedule : mongoTemplate.findAll(ReportSchedule.class)) {
            if (!due(schedule, today)) {
                continue;
            }
            LocalDate from = periodStart(schedule, today);
            LocalDate to = ReportSchedule.WEEKLY.equals(schedule.getCadence())
                    ? from.plusDays(6)
                    : YearMonth.from(from).atEndOfMonth();
            String period = ReportSchedule.WEEKLY.equals(schedule.getCadence())
                    ? from.toString()
                    : YearMonth.from(from).toString();
            boolean claimed = mongoTemplate
                            .updateFirst(
                                    Query.query(Criteria.where("_id")
                                            .is(schedule.getId())
                                            .and("lastSentPeriod")
                                            .ne(period)),
                                    new Update().set("lastSentPeriod", period),
                                    ReportSchedule.class)
                            .getModifiedCount()
                    == 1;
            if (claimed) {
                try {
                    send(schedule, from, to);
                } catch (RuntimeException failed) {
                    // One schedule's failure never stops the others due today. This period stays claimed: it is
                    // logged for the owner rather than mailed twice.
                    log.error("Scheduled report {} for {} failed", schedule.getId(), period, failed);
                }
            }
        }
    }

    private static boolean due(ReportSchedule schedule, LocalDate today) {
        return ReportSchedule.WEEKLY.equals(schedule.getCadence())
                ? today.getDayOfWeek().getValue() == schedule.getDay()
                : today.getDayOfMonth() == schedule.getDay();
    }

    /** The last full week, Monday to Sunday, or the last full month. */
    private static LocalDate periodStart(ReportSchedule schedule, LocalDate today) {
        return ReportSchedule.WEEKLY.equals(schedule.getCadence())
                ? today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
                : today.withDayOfMonth(1).minusMonths(1);
    }

    private void send(ReportSchedule schedule, LocalDate from, LocalDate to) {
        Set<String> open = featureFlags.locations().keySet();
        for (StaffLogin recipient : mongoTemplate.find(
                Query.query(Criteria.where("_id")
                        .in(schedule.getRecipientStaffIds())
                        .and("state")
                        .is(StaffLoginState.ACTIVE)),
                StaffLogin.class)) {
            ReportScope scope = new ReportScope(recipient.getRole(), Set.copyOf(recipient.getLocationIds()));
            if (!scope.readsReports() || recipient.getEmail() == null) {
                continue;
            }
            List<String> locations = (schedule.getLocationIds().isEmpty() ? open : schedule.getLocationIds())
                    .stream()
                            .filter(open::contains)
                            .filter(scope::reaches)
                            .sorted()
                            .toList();
            if (locations.isEmpty()) {
                continue;
            }
            ReportDto report;
            try {
                report = build(schedule.getReport(), from, to, locations, schedule.getDimension(), scope);
            } catch (ResponseStatusException refused) {
                // Outside this recipient's role, or every feature it reads is off: they get nothing.
                log.info(
                        "Scheduled report {} skipped for {}: {}",
                        schedule.getId(),
                        recipient.getId(),
                        refused.getStatusCode());
                continue;
            } catch (RuntimeException failed) {
                // One recipient's report failing never stops the other recipients'.
                log.error("Scheduled report {} failed for {}", schedule.getId(), recipient.getId(), failed);
                continue;
            }
            mailSender.send(new MailMessage(
                    recipient.getEmail(),
                    "Report: " + schedule.getName() + " (" + from + " to " + to + ")",
                    "Your " + schedule.getReport() + " report for " + from + " to " + to
                            + " is attached, for the locations you work at.",
                    List.of(new MailAttachment(
                            ReportCsv.filename(report), ReportCsv.CONTENT_TYPE, ReportCsv.write(report)))));
        }
    }

    private static ReportScheduleDto toDto(ReportSchedule schedule) {
        return new ReportScheduleDto(
                schedule.getId(),
                schedule.getName(),
                schedule.getReport(),
                schedule.getDimension(),
                List.copyOf(schedule.getLocationIds()),
                List.copyOf(schedule.getRecipientStaffIds()),
                schedule.getCadence(),
                schedule.getDay(),
                schedule.getLastSentPeriod(),
                schedule.getCreatedBy(),
                schedule.getCreatedAt());
    }

    // --- scope ---

    private static ReportScope callerScope() {
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        return new ReportScope(access.role(), access.locationIds());
    }

    /** The named locations, or every open location the scope reaches. Unknown or closed is 404, checked first. */
    private List<String> scopeFor(ReportScope scope, List<String> locationIds) {
        Set<String> open = featureFlags.locations().keySet();
        if (locationIds != null && !locationIds.isEmpty()) {
            for (String locationId : locationIds) {
                if (!open.contains(locationId)) {
                    throw ApiProblems.notFound();
                }
            }
            for (String locationId : locationIds) {
                if (!scope.reaches(locationId)) {
                    throw ApiProblems.forbiddenLocation();
                }
            }
            return locationIds.stream().distinct().sorted().toList();
        }
        return open.stream().filter(scope::reaches).sorted().toList();
    }

    private static void requireMoney(ReportScope scope) {
        if (!scope.seesMoney()) {
            throw ApiProblems.forbiddenRole("Your role does not see money figures.");
        }
    }

    private static void requirePeriod(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw ApiProblems.validation("To", "The last day must not be before the first.", "PERIOD_INVALID");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw ApiProblems.validation("To", "Choose a period of at most 366 days.", "PERIOD_TOO_LONG");
        }
    }

    private static MetricPeriod present(MetricPeriod period) {
        if (period.isEmpty()) {
            throw ApiProblems.notFound();
        }
        return period;
    }

    private static String revenueDimension(String dimension) {
        if (dimension == null || dimension.isBlank()) {
            return RevenuePart.LOCATION;
        }
        if (!RevenuePart.dimension(dimension)) {
            throw ApiProblems.validation("Dimension", "Choose plan, location, item or method.", "DIMENSION_UNKNOWN");
        }
        return dimension;
    }

    // --- reading ---

    private static long days(Membership membership) {
        LocalDate last = MetricDefinitions.lastDay(membership);
        return membership.getStartsOn() == null || last == null ? 0 : MetricMaths.days(membership.getStartsOn(), last);
    }

    private String joinMonth(Member member) {
        ZoneId zone = locationGuard.zones().getOrDefault(member.getHomeLocationId(), FALLBACK_ZONE);
        return YearMonth.from(member.getCreatedAt().atZone(zone)).toString();
    }

    private Map<String, String> labels(String dimension, List<RevenuePart> parts) {
        Map<String, String> labels = new HashMap<>();
        if (RevenuePart.PLAN.equals(dimension)) {
            parts.stream()
                    .filter(part -> part.planName() != null)
                    .forEach(part -> labels.put(part.planId(), part.planName()));
        } else if (RevenuePart.LOCATION.equals(dimension)) {
            labels.putAll(
                    locationNames(parts.stream().map(RevenuePart::locationId).toList()));
        }
        return labels;
    }

    private Map<String, String> locationNames(Collection<String> locationIds) {
        Set<String> ids = locationIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<String, String> names = new LinkedHashMap<>();
        for (OrganisationLocation location :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), OrganisationLocation.class)) {
            names.put(location.getId(), location.getName());
        }
        return names;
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

    private static List<Member> members(List<?> records) {
        return records.stream().map(Member.class::cast).toList();
    }

    private static List<Membership> memberships(List<?> records) {
        return records.stream().map(Membership.class::cast).toList();
    }

    private static List<Attendance> attendance(List<?> records) {
        return records.stream().map(Attendance.class::cast).toList();
    }
}
