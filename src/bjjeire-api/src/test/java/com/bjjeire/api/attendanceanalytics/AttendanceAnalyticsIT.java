package com.bjjeire.api.attendanceanalytics;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.metrics.Metric;
import com.bjjeire.api.metrics.MetricRollup;
import com.bjjeire.api.metrics.MetricRollupSweep;
import com.bjjeire.api.metrics.Metrics;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.awaitility.Awaitility;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Peak hours, compaction and class fill (spec 010 slice S10). FIXED_NOW is Sunday 31 May 2026, 01:00 in Dublin, where
 * May is UTC+1 and January UTC+0.
 */
class AttendanceAnalyticsIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "d5000000000000000000002f";
    private static final String ANALYTICS = ApiRoutes.ATTENDANCE_ANALYTICS + "/admin";
    private static final ZoneId DUBLIN = ZoneId.of("Europe/Dublin");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private Metrics metrics;

    @Autowired
    private MetricRollupSweep rollupSweep;

    private String member;

    @BeforeEach
    void twoLocations() {
        mongoTemplate.remove(new Query(), MetricRollup.class);
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        for (String feature : List.of("Gym", "Attendance", "AttendanceAnalytics")) {
            switchOn(feature);
        }
        member = new ObjectId().toHexString();
        mongoTemplate.insert(Member.builder()
                .id(member)
                .name("aoife")
                .homeLocationId(HERE)
                .state(Member.ACTIVE)
                .build());
    }

    @Test
    @Tag("#9300")
    void shouldShowAttendanceByHourAndWeekdayForEachLocationAndHowItChanges() {
        // Tuesday 19 May at 18:xx and Saturday 23 May at 10:15 in Dublin; one in April; one at Cork.
        checkIn(HERE, null, "2026-05-19T18:05");
        checkIn(HERE, null, "2026-05-19T18:20");
        checkIn(HERE, null, "2026-05-19T18:55");
        checkIn(HERE, null, "2026-05-23T10:15");
        checkIn(HERE, null, "2026-04-14T18:30");
        checkIn(THERE, null, "2026-05-20T07:00");
        for (String day : List.of("2026-05-19", "2026-05-23", "2026-04-14")) {
            metrics.refresh(Metric.CHECK_INS_BY_HOUR, HERE, LocalDate.parse(day));
        }
        metrics.refresh(Metric.CHECK_INS_BY_HOUR, THERE, LocalDate.parse("2026-05-20"));

        JsonNode peak = body(get(ANALYTICS + "/peak-hours?from=2026-04-01&to=2026-05-31", OWNER_TOKEN));

        JsonNode dublin = location(peak, HERE);
        assertThat(cell(dublin, 2, 18)).isEqualTo(4);
        assertThat(cell(dublin, 6, 10)).isEqualTo(1);
        assertThat(dublin.path("busiest").path("weekday").asInt()).isEqualTo(2);
        assertThat(dublin.path("busiest").path("hour").asInt()).isEqualTo(18);
        assertThat(dublin.path("months").findValuesAsString("month")).containsExactly("2026-04", "2026-05");
        assertThat(dublin.path("months").findValues("value").stream().map(JsonNode::asLong))
                .containsExactly(1L, 4L);
        assertThat(cell(location(peak, THERE), 3, 7)).isEqualTo(1);

        JsonNode manager = body(get(ANALYTICS + "/peak-hours?from=2026-04-01&to=2026-05-31", MANAGER_TOKEN));
        assertThat(manager.path("locations")).hasSize(1);
        assertThat(location(manager, HERE).path("locationId").asString()).isEqualTo(HERE);
        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            ResponseEntity<String> refused = get(ANALYTICS + "/peak-hours?from=2026-04-01&to=2026-05-31", token);
            assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(JSON.readTree(refused.getBody()).path("reason").asString())
                    .isEqualTo("role");
        }
        switchOff("AttendanceAnalytics");
        assertThat(get(ANALYTICS + "/peak-hours?from=2026-04-01&to=2026-05-31", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9300")
    void shouldCompactDailyRollupsOlderThanNinetyDaysIntoMonthlyOnesKeepingHourAndWeekday() {
        // Tuesday 13 January 19:00 twice, Friday 6 February 07:30, and Tuesday 14 April 18:30 (within 90 days).
        checkIn(HERE, null, "2026-01-13T19:00");
        checkIn(HERE, null, "2026-01-13T19:40");
        checkIn(HERE, null, "2026-02-06T07:30");
        checkIn(HERE, null, "2026-04-14T18:30");
        for (String day : List.of("2026-01-13", "2026-02-06", "2026-04-14")) {
            metrics.refresh(Metric.CHECK_INS_BY_HOUR, HERE, LocalDate.parse(day));
            metrics.refresh(Metric.CHECK_INS, HERE, LocalDate.parse(day));
        }
        JsonNode before = body(get(ANALYTICS + "/peak-hours?from=2026-01-01&to=2026-05-31", OWNER_TOKEN));

        rollupSweep.sweep();
        rollupSweep.sweep();

        assertThat(rollups(null, LocalDate.parse("2026-01-13"))).isEmpty();
        assertThat(rollups(null, LocalDate.parse("2026-02-06"))).isEmpty();
        assertThat(rollups(null, LocalDate.parse("2026-04-14"))).isNotEmpty();
        List<MetricRollup> january = rollups("month", LocalDate.parse("2026-01-01"));
        assertThat(january)
                .filteredOn(rollup -> rollup.getMetric().equals("checkInsByHour"))
                .singleElement()
                .satisfies(rollup -> {
                    assertThat(rollup.getDimensions())
                            .containsEntry("hour", "19")
                            .containsEntry("weekday", "2");
                    assertThat(rollup.getValue()).isEqualTo(2);
                });
        assertThat(january)
                .filteredOn(rollup -> rollup.getMetric().equals("checkIns"))
                .singleElement()
                .satisfies(rollup -> assertThat(rollup.getValue()).isEqualTo(2));

        JsonNode after = body(get(ANALYTICS + "/peak-hours?from=2026-01-01&to=2026-05-31", OWNER_TOKEN));
        assertThat(after).isEqualTo(before);
        assertThat(cell(location(after, HERE), 2, 19)).isEqualTo(2);
        assertThat(cell(location(after, HERE), 5, 7)).isEqualTo(1);
    }

    @Test
    @Tag("#9301")
    void shouldShowEachClassesAverageFillItsTrendAndWhichFillOrRunUnder() {
        String fundamentals = timetableClass(HERE, "Fundamentals", 20, null);
        String openMat = timetableClass(HERE, "Open mat", null, 10);
        String competition = timetableClass(HERE, "Competition", 12, null);
        String drilling = timetableClass(HERE, "Drilling", null, null);
        String cork = timetableClass(THERE, "Cork No-Gi", 10, null);

        session(fundamentals, HERE, "2026-05-05T19:00", 20, ClassSession.DONE, 18);
        session(fundamentals, HERE, "2026-05-12T19:00", 20, ClassSession.DONE, 16);
        session(fundamentals, HERE, "2026-05-13T19:00", 20, ClassSession.CANCELLED, 0);
        session(fundamentals, HERE, "2026-06-02T19:00", 20, ClassSession.SCHEDULED, 0);
        session(openMat, HERE, "2026-05-09T11:00", null, ClassSession.DONE, 2);
        session(openMat, HERE, "2026-05-16T11:00", null, ClassSession.DONE, 3);
        session(competition, HERE, "2026-05-14T20:00", null, ClassSession.DONE, 1);
        session(drilling, HERE, "2026-05-15T20:00", null, ClassSession.DONE, 4);
        session(cork, THERE, "2026-05-15T20:00", 10, ClassSession.DONE, 9);

        JsonNode classes = body(get(ANALYTICS + "/classes?from=2026-05-01&to=2026-05-31", OWNER_TOKEN));

        assertThat(classes.path("below").asInt()).isEqualTo(25);
        assertThat(classes.path("fills").asInt()).isEqualTo(80);
        JsonNode fund = byName(classes, "Fundamentals");
        assertThat(fund.path("sessions").asInt()).isEqualTo(2);
        assertThat(fund.path("checkIns").asLong()).isEqualTo(34);
        assertThat(fund.path("basis").asString()).isEqualTo("capacity");
        assertThat(fund.path("averageFill").asInt()).isEqualTo(85);
        assertThat(fund.path("status").asString()).isEqualTo("fills");
        assertThat(fund.path("trend").findValuesAsString("weekStart")).containsExactly("2026-05-04", "2026-05-11");
        assertThat(fund.path("trend").findValues("fill").stream().map(JsonNode::asInt))
                .containsExactly(90, 80);
        JsonNode mat = byName(classes, "Open mat");
        assertThat(mat.path("basis").asString()).isEqualTo("usualSize");
        assertThat(mat.path("averageFill").asInt()).isEqualTo(25);
        assertThat(mat.path("status").asString()).isEqualTo("between");
        JsonNode comp = byName(classes, "Competition");
        assertThat(comp.path("averageFill").asInt()).isEqualTo(8);
        assertThat(comp.path("status").asString()).isEqualTo("under");
        JsonNode drill = byName(classes, "Drilling");
        assertThat(drill.path("checkIns").asLong()).isEqualTo(4);
        assertThat(drill.has("averageFill")).isFalse();
        assertThat(drill.has("status")).isFalse();
        assertThat(byName(classes, "Cork No-Gi").path("averageFill").asInt()).isEqualTo(90);

        JsonNode stricter =
                body(get(ANALYTICS + "/classes?from=2026-05-01&to=2026-05-31&below=30&fills=95", OWNER_TOKEN));
        assertThat(byName(stricter, "Open mat").path("status").asString()).isEqualTo("under");
        assertThat(byName(stricter, "Fundamentals").path("status").asString()).isEqualTo("between");
        assertThat(get(ANALYTICS + "/classes?from=2026-05-01&to=2026-05-31&below=90&fills=80", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        JsonNode manager = body(get(ANALYTICS + "/classes?from=2026-05-01&to=2026-05-31", MANAGER_TOKEN));
        assertThat(manager.path("classes").findValuesAsString("locationId")).containsOnly(HERE);
        assertThat(get(ANALYTICS + "/classes?from=2026-05-01&to=2026-05-31&locationId=" + THERE, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9300")
    void shouldBuildPeakHoursFromCheckInsRecordedBeforeTheRollupsExisted() {
        // History from before slice S10: records, and no rollups at all. A January Tuesday at 19:00 (now compacted
        // into a month) and a May Thursday at 18:00 (still daily).
        checkIn(HERE, null, "2026-01-13T19:00");
        checkIn(HERE, null, "2026-05-21T18:00");
        checkIn(HERE, null, "2026-05-21T18:20");

        rollupSweep.sweep();

        JsonNode here = location(body(get(ANALYTICS + "/peak-hours?from=2026-01-01&to=2026-05-31", OWNER_TOKEN)), HERE);
        assertThat(cell(here, 2, 19)).isEqualTo(1);
        assertThat(cell(here, 4, 18)).isEqualTo(2);
        assertThat(rollups("month", LocalDate.parse("2026-01-01"))).isNotEmpty();
        assertThat(rollups(null, LocalDate.parse("2026-01-13"))).isEmpty();
    }

    @Test
    @Tag("#9300")
    void shouldCountALateCheckInOnACompactedDayOnce() {
        checkIn(HERE, null, "2026-01-13T19:00");
        metrics.refresh(Metric.CHECK_INS_BY_HOUR, HERE, LocalDate.parse("2026-01-13"));
        rollupSweep.sweep();
        assertThat(rollups(null, LocalDate.parse("2026-01-13"))).isEmpty();

        // A check-in added afterwards for that compacted day: the month is recounted, never a second daily row.
        checkIn(HERE, null, "2026-01-13T19:30");
        metrics.refresh(Metric.CHECK_INS_BY_HOUR, HERE, LocalDate.parse("2026-01-13"));

        assertThat(rollups(null, LocalDate.parse("2026-01-13"))).isEmpty();
        JsonNode here = location(body(get(ANALYTICS + "/peak-hours?from=2026-01-01&to=2026-01-31", OWNER_TOKEN)), HERE);
        assertThat(cell(here, 2, 19)).isEqualTo(2);
    }

    @Test
    @Tag("#9300")
    void shouldAddACheckInRecordedThroughTheApiToItsHourCell() {
        String plan = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(plan)
                .name("Monthly")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .anyOpenHours(true)
                .active(true)
                .build());
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(member)
                .planId(plan)
                .soldAtLocationId(HERE)
                .startsOn(LocalDate.parse("2026-01-01"))
                .state(Membership.ACTIVE)
                .build());
        String classId = timetableClass(HERE, "Fundamentals", 20, null);
        String sessionId = new ObjectId().toHexString();
        mongoTemplate.insert(ClassSession.builder()
                .id(sessionId)
                .classId(classId)
                .locationId(HERE)
                .startsAt(FIXED_NOW.plus(Duration.ofHours(20)))
                .endsAt(FIXED_NOW.plus(Duration.ofHours(21)))
                .capacity(20)
                .state(ClassSession.SCHEDULED)
                .build());

        ResponseEntity<String> marked = restTemplate.exchange(
                ApiRoutes.ATTENDANCE + "/admin/roll-call",
                HttpMethod.POST,
                jsonEntity(
                        "{\"sessionId\":\"%s\",\"memberIds\":[\"%s\"],\"opId\":\"op-hours\"}"
                                .formatted(sessionId, member),
                        COACH_TOKEN),
                String.class);
        assertThat(marked.getStatusCode()).as(marked.getBody()).isEqualTo(HttpStatus.OK);

        // FIXED_NOW is Sunday 31 May 01:00 in Dublin.
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> cell(
                                location(
                                        body(get(ANALYTICS + "/peak-hours?from=2026-05-31&to=2026-05-31", OWNER_TOKEN)),
                                        HERE),
                                7,
                                1)
                        == 1);
    }

    // --- data ---

    private void checkIn(String locationId, String sessionId, String localTime) {
        LocalDateTime local = LocalDateTime.parse(localTime);
        mongoTemplate.insert(Attendance.builder()
                .id(new ObjectId().toHexString())
                // One check-in per member and session: a session's check-ins are different members.
                .memberId(sessionId == null ? member : new ObjectId().toHexString())
                .sessionId(sessionId)
                .locationId(locationId)
                .at(local.atZone(DUBLIN).toInstant())
                .sessionDate(local.toLocalDate())
                .method(Attendance.FRONT_DESK)
                .opId(new ObjectId().toHexString())
                .build());
    }

    private String timetableClass(String locationId, String name, Integer capacity, Integer usualSize) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(TimetableClass.builder()
                .id(id)
                .locationId(locationId)
                .name(name)
                .weekday(2)
                .startsAt("19:00")
                .durationMinutes(60)
                .capacity(capacity)
                .usualSize(usualSize)
                .build());
        return id;
    }

    private void session(String classId, String locationId, String localStart, Integer capacity, String state, int in) {
        String id = new ObjectId().toHexString();
        LocalDateTime start = LocalDateTime.parse(localStart);
        mongoTemplate.insert(ClassSession.builder()
                .id(id)
                .classId(classId)
                .locationId(locationId)
                .startsAt(start.atZone(DUBLIN).toInstant())
                .endsAt(start.atZone(DUBLIN).toInstant().plus(Duration.ofHours(1)))
                .capacity(capacity)
                .state(state)
                .build());
        for (int i = 0; i < in; i++) {
            checkIn(locationId, id, localStart);
        }
    }

    private List<MetricRollup> rollups(String grain, LocalDate day) {
        Criteria criteria = Criteria.where("locationId")
                .is(HERE)
                .and("day")
                .is(day)
                .and("grain")
                .is(grain);
        return mongoTemplate.find(Query.query(criteria), MetricRollup.class);
    }

    // --- switches ---

    private void switchOn(String feature) {
        putFeature(feature, "{\"scope\":\"allLocations\",\"version\":%d}");
    }

    private void switchOff(String feature) {
        putFeature(feature, "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}");
    }

    private void putFeature(String feature, String bodyTemplate) {
        long version = 0;
        for (JsonNode row : body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN))) {
            if (feature.equals(row.path("feature").asString())
                    || feature.equals(row.path("follows").asString())) {
                version = row.path("version").asLong(0);
            }
        }
        ResponseEntity<String> saved = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                HttpMethod.PUT,
                jsonEntity(bodyTemplate.formatted(version), OWNER_TOKEN),
                String.class);
        assertThat(saved.getStatusCode()).as(feature + " " + saved.getBody()).isEqualTo(HttpStatus.OK);
        featureFlags.evict();
    }

    // --- reading ---

    private static JsonNode location(JsonNode peak, String locationId) {
        for (JsonNode location : peak.path("locations")) {
            if (locationId.equals(location.path("locationId").asString())) {
                return location;
            }
        }
        throw new AssertionError("No location " + locationId + " in " + peak);
    }

    private static long cell(JsonNode location, int weekday, int hour) {
        for (JsonNode cell : location.path("cells")) {
            if (cell.path("weekday").asInt() == weekday && cell.path("hour").asInt() == hour) {
                return cell.path("value").asLong();
            }
        }
        return 0;
    }

    private static JsonNode byName(JsonNode classes, String name) {
        for (JsonNode row : classes.path("classes")) {
            if (name.equals(row.path("name").asString())) {
                return row;
            }
        }
        throw new AssertionError("No class " + name + " in " + classes);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> get(String path, String token) {
        return restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null, token), String.class);
    }
}
