package com.bjjeire.api.attendanceanalytics;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.ClassFillDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.ClassFillReportDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.LocationPeakHoursDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.MonthTotalDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.PeakHourCellDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.PeakHoursDto;
import com.bjjeire.api.attendanceanalytics.AttendanceAnalyticsDtos.WeekFillDto;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.metrics.HourCell;
import com.bjjeire.api.metrics.Metric;
import com.bjjeire.api.metrics.MetricMaths;
import com.bjjeire.api.metrics.MetricPeriod;
import com.bjjeire.api.metrics.Metrics;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Attendance patterns from the metric catalogue (ADR-0034): peak hours from the {@code checkInsByHour} rollups, class
 * fill from the {@code averageFill} rule over sessions and their check-ins.
 */
@Service
@Profile("!seeder")
public class AttendanceAnalyticsServiceImpl implements AttendanceAnalyticsService {
    static final int MAX_DAYS = 366;
    static final String CAPACITY = "capacity";
    static final String USUAL_SIZE = "usualSize";

    private final MongoTemplate mongoTemplate;
    private final Metrics metrics;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** Wires the collaborators. */
    public AttendanceAnalyticsServiceImpl(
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
    public PeakHoursDto peakHours(LocalDate from, LocalDate to, List<String> locationIds) {
        requirePeriod(from, to);
        MetricPeriod period = present(metrics.period(Metric.CHECK_INS_BY_HOUR, scope(locationIds), from, to));
        Map<String, String> names = locationNames(period.locationIds());
        List<LocationPeakHoursDto> locations = new ArrayList<>();
        for (String locationId : period.locationIds()) {
            Map<Integer, Long> cells = new TreeMap<>();
            Map<YearMonth, Long> months = new TreeMap<>();
            for (YearMonth month = YearMonth.from(from);
                    !month.isAfter(YearMonth.from(to));
                    month = month.plusMonths(1)) {
                months.put(month, 0L);
            }
            for (HourCell cell : metrics.hourCells(locationId, from, to)) {
                cells.merge(cell.weekday() * 100 + cell.hour(), cell.value(), Long::sum);
                months.merge(cell.month(), cell.value(), Long::sum);
            }
            List<PeakHourCellDto> cellRows = cells.entrySet().stream()
                    .map(entry -> new PeakHourCellDto(entry.getKey() / 100, entry.getKey() % 100, entry.getValue()))
                    .toList();
            PeakHourCellDto busiest = cellRows.stream()
                    .max(Comparator.comparingLong(PeakHourCellDto::value)
                            .thenComparing(Comparator.comparingInt(PeakHourCellDto::weekday)
                                    .reversed())
                            .thenComparing(Comparator.comparingInt(PeakHourCellDto::hour)
                                    .reversed()))
                    .orElse(null);
            locations.add(new LocationPeakHoursDto(
                    locationId,
                    names.get(locationId),
                    cellRows,
                    months.entrySet().stream()
                            .map(entry -> new MonthTotalDto(entry.getKey().toString(), entry.getValue()))
                            .toList(),
                    busiest));
        }
        return new PeakHoursDto(from, to, locations);
    }

    @Override
    public ClassFillReportDto classes(LocalDate from, LocalDate to, List<String> locationIds, int below, int fills) {
        requirePeriod(from, to);
        if (below < 1 || fills > 100 || below >= fills) {
            throw ApiProblems.validation(
                    "Below", "Choose levels from 1 to 100, the lower under the higher.", "FILL_LEVELS_INVALID");
        }
        MetricPeriod period = present(metrics.period(Metric.AVERAGE_FILL, scope(locationIds), from, to));
        Instant now = clock.instant();
        List<ClassSession> sessions = metrics.records(Metric.AVERAGE_FILL, period).stream()
                .map(ClassSession.class::cast)
                .filter(session ->
                        session.getStartsAt() != null && !session.getStartsAt().isAfter(now))
                .toList();
        Map<String, Long> checkIns = checkIns(sessions);
        Map<String, TimetableClass> classes = classes(sessions);
        Map<String, ZoneId> zones = locationGuard.zones();
        Map<String, List<ClassSession>> byClass = sessions.stream()
                .filter(session -> session.getClassId() != null)
                .collect(Collectors.groupingBy(ClassSession::getClassId));
        List<ClassFillDto> rows = new ArrayList<>();
        for (Map.Entry<String, List<ClassSession>> entry : byClass.entrySet()) {
            rows.add(classFill(
                    entry.getKey(), entry.getValue(), classes.get(entry.getKey()), checkIns, zones, below, fills));
        }
        rows.sort(Comparator.comparing(ClassFillDto::locationId)
                .thenComparing(ClassFillDto::name, Comparator.nullsLast(String::compareTo)));
        return new ClassFillReportDto(from, to, below, fills, rows);
    }

    private static ClassFillDto classFill(
            String classId,
            List<ClassSession> sessions,
            TimetableClass timetableClass,
            Map<String, Long> checkIns,
            Map<String, ZoneId> zones,
            int below,
            int fills) {
        String locationId = sessions.getFirst().getLocationId();
        ZoneId zone = zones.getOrDefault(locationId, ZoneId.of("Europe/Dublin"));
        long total = sessions.stream()
                .mapToLong(session -> checkIns.getOrDefault(session.getId(), 0L))
                .sum();
        List<Double> fillsOf = new ArrayList<>();
        Map<LocalDate, List<Double>> byWeek = new TreeMap<>();
        boolean capacity = false;
        for (ClassSession session : sessions) {
            Integer places = places(session, timetableClass);
            if (places == null || places <= 0) {
                continue;
            }
            capacity |= session.getCapacity() != null || timetableClass.getCapacity() != null;
            double fill = MetricMaths.fillPercent(checkIns.getOrDefault(session.getId(), 0L), places);
            fillsOf.add(fill);
            LocalDate weekStart = session.getStartsAt()
                    .atZone(zone)
                    .toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            byWeek.computeIfAbsent(weekStart, week -> new ArrayList<>()).add(fill);
        }
        if (fillsOf.isEmpty()) {
            return new ClassFillDto(
                    classId, name(timetableClass), locationId, sessions.size(), total, null, null, null, List.of());
        }
        int average = MetricMaths.averageFill(fillsOf);
        return new ClassFillDto(
                classId,
                name(timetableClass),
                locationId,
                sessions.size(),
                total,
                capacity ? CAPACITY : USUAL_SIZE,
                average,
                MetricMaths.status(average, below, fills),
                byWeek.entrySet().stream()
                        .map(week -> new WeekFillDto(week.getKey(), MetricMaths.averageFill(week.getValue())))
                        .toList());
    }

    private static String name(TimetableClass timetableClass) {
        return timetableClass == null ? null : timetableClass.getName();
    }

    /** The session's capacity, else the class's capacity, else the class's usual size. */
    private static Integer places(ClassSession session, TimetableClass timetableClass) {
        if (session.getCapacity() != null) {
            return session.getCapacity();
        }
        if (timetableClass == null) {
            return null;
        }
        return timetableClass.getCapacity() != null ? timetableClass.getCapacity() : timetableClass.getUsualSize();
    }

    private Map<String, Long> checkIns(List<ClassSession> sessions) {
        if (sessions.isEmpty()) {
            return Map.of();
        }
        Aggregation bySession = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("sessionId")
                        .in(sessions.stream().map(ClassSession::getId).toList())),
                Aggregation.group("sessionId").count().as("value"));
        Map<String, Long> counts = new HashMap<>();
        for (Document row : mongoTemplate
                .aggregate(bySession, Attendance.class, Document.class)
                .getMappedResults()) {
            counts.put(row.getString("_id"), ((Number) row.get("value")).longValue());
        }
        return counts;
    }

    private Map<String, TimetableClass> classes(List<ClassSession> sessions) {
        Set<String> ids = sessions.stream()
                .map(ClassSession::getClassId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), TimetableClass.class).stream()
                .collect(Collectors.toMap(TimetableClass::getId, timetableClass -> timetableClass));
    }

    // --- scope ---

    /** The named locations, or every open location the caller works at. Unknown or closed is 404, checked first. */
    private List<String> scope(List<String> locationIds) {
        Set<String> open = featureFlags.locations().keySet();
        StaffAccess access = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        if (locationIds != null && !locationIds.isEmpty()) {
            for (String locationId : locationIds) {
                if (!open.contains(locationId)) {
                    throw ApiProblems.notFound();
                }
            }
            for (String locationId : locationIds) {
                if (!access.canReach(locationId)) {
                    throw ApiProblems.forbiddenLocation();
                }
            }
            return locationIds.stream().distinct().sorted().toList();
        }
        return open.stream().filter(access::canReach).sorted().toList();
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

    private Map<String, String> locationNames(List<String> locationIds) {
        Map<String, String> names = new HashMap<>();
        for (OrganisationLocation location :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(locationIds)), OrganisationLocation.class)) {
            names.put(location.getId(), location.getName());
        }
        return names;
    }
}
