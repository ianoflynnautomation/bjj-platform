package com.bjjeire.api.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.GymPayment;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.metrics.MetricRollup;
import com.bjjeire.api.metrics.MetricRollupSweep;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.awaitility.Awaitility;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The today screen (spec 010 slice S5). FIXED_NOW is Sunday 31 May 2026, 01:00 in Dublin: the week began on Monday 25
 * May and the month on 1 May. Each figure is checked against its drill-down list (FR-081).
 */
class DashboardIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "d5000000000000000000000f";
    private static final String DASHBOARD = ApiRoutes.DASHBOARD + "/admin";
    private static final LocalDate TODAY = LocalDate.parse("2026-05-31");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MetricRollupSweep rollupSweep;

    private final Map<String, String> members = new HashMap<>();
    private String hereClass;

    @BeforeEach
    void twoLocationsWithAWeekOfRecords() {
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
        switchOn("Dashboard");
        switchOn("Gym");
        switchOn("Attendance");

        member("aoife", HERE, Member.ACTIVE, "2026-05-26T09:00:00Z");
        member("brian", HERE, Member.ACTIVE, "2026-04-01T09:00:00Z");
        member("ciara", HERE, Member.INACTIVE, "2026-05-27T09:00:00Z");
        member("donal", HERE, Member.DELETED, "2026-05-28T09:00:00Z");
        member("eimear", THERE, Member.ACTIVE, "2026-05-29T09:00:00Z");
        member("fiona", HERE, Member.ACTIVE, "2026-05-24T22:00:00Z"); // Sunday 23:00 in Dublin: last week

        trial("ciara", HERE, "2026-05-27");
        trial("eimear", THERE, "2026-05-20");

        hereClass = timetableClass(HERE, "Fundamentals");
        String hereSession = session(hereClass, HERE, FIXED_NOW.plus(Duration.ofHours(17)), ClassSession.SCHEDULED, 3);
        session(hereClass, HERE, FIXED_NOW.plus(Duration.ofHours(19)), ClassSession.CANCELLED, 0);
        session(hereClass, HERE, FIXED_NOW.plus(Duration.ofHours(41)), ClassSession.SCHEDULED, 0);
        String thereSession = session(
                timetableClass(THERE, "No-Gi"), THERE, FIXED_NOW.plus(Duration.ofHours(18)), ClassSession.SCHEDULED, 1);

        attend("aoife", hereSession, HERE, TODAY);
        attend("brian", hereSession, HERE, TODAY);
        attend("eimear", thereSession, THERE, TODAY);
        attend("brian", null, HERE, TODAY.minusDays(1));

        payment("aoife", HERE, 5000, GymPayment.SUCCEEDED, "2026-05-10T10:00:00Z");
        payment("brian", HERE, 3000, GymPayment.SUCCEEDED, "2026-04-15T10:00:00Z");
        payment("brian", HERE, 4000, GymPayment.FAILED, "2026-05-12T10:00:00Z");
        payment("eimear", THERE, 2000, GymPayment.SUCCEEDED, "2026-05-11T10:00:00Z");
    }

    @Test
    @Tag("#9280")
    void shouldShowTodaysClassesMembersNewMembersAndTrialsAndMoneyOnlyWithBilling() {
        JsonNode withoutBilling = body(get(DASHBOARD, OWNER_TOKEN));

        assertThat(withoutBilling.path("day").asString()).isEqualTo("2026-05-31");
        assertThat(value(withoutBilling, "sessions")).isEqualTo(2);
        assertThat(value(withoutBilling, "checkIns")).isEqualTo(3);
        assertThat(value(withoutBilling, "activeMembers")).isEqualTo(4);
        assertThat(value(withoutBilling, "newMembers")).isEqualTo(3);
        assertThat(value(withoutBilling, "newTrials")).isEqualTo(1);
        assertThat(keys(withoutBilling)).doesNotContain("revenue", "failedPayments", "membersDrifting");
        JsonNode fundamentals = sessionRow(withoutBilling, HERE);
        assertThat(fundamentals.path("label").asString()).isEqualTo("Fundamentals");
        assertThat(fundamentals.path("checkIns").asInt()).isEqualTo(2);
        assertThat(fundamentals.path("capacity").asInt()).isEqualTo(20);
        assertThat(fundamentals.has("booked")).isFalse();
        for (JsonNode figure : withoutBilling.path("figures")) {
            assertThat(figure.path("version").asInt()).isPositive();
        }

        switchOn("Billing");
        JsonNode withBilling = body(get(DASHBOARD, OWNER_TOKEN));

        JsonNode revenue = figure(withBilling, "revenue");
        assertThat(revenue.path("value").asLong()).isEqualTo(7000);
        assertThat(revenue.path("previous").asLong()).isEqualTo(3000);
        assertThat(revenue.path("currency").asString()).isEqualTo("EUR");
        assertThat(value(withBilling, "failedPayments")).isEqualTo(1);
    }

    @Test
    @Tag("#9281")
    void shouldLeadEveryFigureToTheRecordsBehindItWithMatchingCounts() {
        switchOn("Billing");
        JsonNode dashboard = body(get(DASHBOARD, OWNER_TOKEN));

        for (JsonNode figure : dashboard.path("figures")) {
            String key = figure.path("key").asString();
            JsonNode drill = body(get(DASHBOARD + "/figure/" + key, OWNER_TOKEN));
            assertThat(drill.path("version").asInt())
                    .as(key)
                    .isEqualTo(figure.path("version").asInt());
            if ("revenue".equals(key)) {
                assertThat(sum(drill)).as(key).isEqualTo(figure.path("value").asLong());
                assertThat(drill.path("total").asLong()).isEqualTo(7000);
                JsonNode lastMonth = body(get(DASHBOARD + "/figure/revenue?previous=true", OWNER_TOKEN));
                assertThat(sum(lastMonth)).isEqualTo(figure.path("previous").asLong());
            } else {
                assertThat(drill.path("count").asLong())
                        .as(key)
                        .isEqualTo(figure.path("value").asLong());
                assertThat(drill.path("rows"))
                        .as(key)
                        .hasSize(figure.path("value").asInt());
            }
        }
        JsonNode newMembers = body(get(DASHBOARD + "/figure/newMembers", OWNER_TOKEN));
        assertThat(newMembers.path("rows").findValuesAsString("label"))
                .containsExactlyInAnyOrder("aoife", "ciara", "eimear");
        JsonNode checkIns = body(get(DASHBOARD + "/figure/checkIns?locationId=" + HERE, OWNER_TOKEN));
        assertThat(checkIns.path("rows").findValuesAsString("label")).containsExactlyInAnyOrder("aoife", "brian");
        assertThat(get(DASHBOARD + "/figure/takings", OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9282")
    void shouldShowAManagerOnlyTheirLocationsAndNoMoneyToCoachesOrFrontDesk() {
        switchOn("Billing");

        JsonNode manager = body(get(DASHBOARD, MANAGER_TOKEN));
        assertThat(manager.path("locationIds").get(0).asString()).isEqualTo(HERE);
        assertThat(manager.path("locationIds")).hasSize(1);
        assertThat(value(manager, "activeMembers")).isEqualTo(3);
        assertThat(value(manager, "checkIns")).isEqualTo(2);
        assertThat(figure(manager, "revenue").path("value").asLong()).isEqualTo(5000);
        assertThat(body(get(DASHBOARD + "/figure/activeMembers", MANAGER_TOKEN))
                        .path("rows")
                        .findValuesAsString("locationId"))
                .containsOnly(HERE);
        ResponseEntity<String> elsewhere = get(DASHBOARD + "?locationId=" + THERE, MANAGER_TOKEN);
        assertThat(elsewhere.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(JSON.readTree(elsewhere.getBody()).path("reason").asString()).isEqualTo("location");
        assertThat(get(DASHBOARD + "/figure/activeMembers?locationId=" + THERE, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        // An unknown or closed location is 404 for everyone, before the location check.
        String unknown = new ObjectId().toHexString();
        assertThat(get(DASHBOARD + "?locationId=" + unknown, MANAGER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(DASHBOARD + "/figure/activeMembers?locationId=" + unknown, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            ResponseEntity<String> response = get(DASHBOARD, token);
            JsonNode dashboard = body(response);
            assertThat(keys(dashboard))
                    .contains("activeMembers", "checkIns")
                    .doesNotContain("revenue", "failedPayments");
            assertThat(response.getBody()).doesNotContain("\"currency\"").doesNotContain("\"previous\"");
            assertThat(get(DASHBOARD + "/figure/revenue", token).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(get(DASHBOARD + "/figure/failedPayments", token).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
        String thereCoach = staffToken("5af0000000000000000000d5", StaffRole.COACH);
        insertStaff(
                "5af0000000000000000000d5", "cork.coach@example.test", "Cara Coach", StaffRole.COACH, List.of(THERE));
        assertThat(value(body(get(DASHBOARD, thereCoach)), "activeMembers")).isEqualTo(1);
    }

    @Test
    @Tag("#9283")
    void shouldLeaveOutTheFiguresOfFeaturesThatAreOff() {
        switchOff("Attendance");
        JsonNode noAttendance = body(get(DASHBOARD, OWNER_TOKEN));
        assertThat(keys(noAttendance)).doesNotContain("checkIns").contains("sessions", "activeMembers");
        assertThat(sessionRow(noAttendance, HERE).has("checkIns")).isFalse();
        assertThat(noAttendance.has("checkInTrend")).isFalse();
        assertThat(get(DASHBOARD + "/figure/checkIns", OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(DASHBOARD + "/figure/revenue", OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        switchOn("Booking");
        assertThat(sessionRow(body(get(DASHBOARD, OWNER_TOKEN)), HERE)
                        .path("booked")
                        .asInt())
                .isEqualTo(3);

        switchOff("Booking");
        putFeature(
                "Gym",
                "{\"scope\":\"chosenLocations\",\"locationIds\":[\"" + THERE
                        + "\"],\"version\":%d,\"confirmImpact\":true}");
        JsonNode gymOnlyThere = body(get(DASHBOARD, OWNER_TOKEN));
        assertThat(value(gymOnlyThere, "activeMembers")).isEqualTo(1);
        assertThat(value(gymOnlyThere, "sessions")).isEqualTo(1);

        switchOff("Gym");
        JsonNode nothingOn = body(get(DASHBOARD, OWNER_TOKEN));
        assertThat(nothingOn.path("figures")).isEmpty();
        assertThat(nothingOn.has("sessions")).isFalse();

        switchOff("Dashboard");
        assertThat(get(DASHBOARD, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9281")
    void shouldKeepTheDailyCheckInRollupInStepWithTheRecordsAndRebuildIt() {
        String session = session(hereClass, HERE, FIXED_NOW.plus(Duration.ofHours(20)), ClassSession.SCHEDULED, 0);
        openMembership("fiona", HERE);
        assertThat(post(
                                ApiRoutes.ATTENDANCE + "/admin/roll-call",
                                "{\"sessionId\":\"%s\",\"memberIds\":[\"%s\"],\"opId\":\"op-dashboard\"}"
                                        .formatted(session, members.get("fiona")),
                                COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rollup(HERE, TODAY) == 3);
        long listenerTotal = rollup(HERE, TODAY);
        mongoTemplate.remove(new Query(), MetricRollup.class);

        rollupSweep.sweep();

        assertThat(rollup(HERE, TODAY)).isEqualTo(listenerTotal);
        assertThat(rollup(HERE, TODAY.minusDays(1))).isEqualTo(1);
        assertThat(rollup(THERE, TODAY)).isEqualTo(1);
        JsonNode trend = body(get(DASHBOARD, OWNER_TOKEN)).path("checkInTrend");
        assertThat(trend).hasSize(7);
        assertThat(trend.get(6).path("day").asString()).isEqualTo("2026-05-31");
        assertThat(trend.get(6).path("value").asLong()).isEqualTo(4);
        assertThat(trend.get(5).path("value").asLong()).isEqualTo(1);
        assertThat(trend.get(0).path("value").asLong()).isZero();
        assertThat(value(body(get(DASHBOARD, OWNER_TOKEN)), "checkIns")).isEqualTo(4);
    }

    @Test
    @Tag("#9280")
    void shouldReadEachLocationOnItsOwnDayAndNeverAddCurrenciesTogether() {
        // 31 May 00:00 UTC is still 30 May in New York: that location's today is the 30th.
        String newYork = "d50000000000000000000010";
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(newYork)
                .name("New York")
                .timeZone("America/New_York")
                .currency("USD")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        switchOn("Gym");
        switchOn("Attendance");
        switchOn("Billing");
        member("gwen", newYork, Member.ACTIVE, "2026-05-01T09:00:00Z");
        attend("gwen", null, newYork, LocalDate.parse("2026-05-30"));
        attend("gwen", null, newYork, LocalDate.parse("2026-05-29"));
        payment("gwen", newYork, 9000, GymPayment.SUCCEEDED, "2026-05-20T10:00:00Z", "USD");

        rollupSweep.sweep();
        JsonNode dashboard = body(get(DASHBOARD, OWNER_TOKEN));

        assertThat(value(dashboard, "checkIns")).isEqualTo(4);
        JsonNode trend = dashboard.path("checkInTrend");
        assertThat(trend).hasSize(7);
        assertThat(trend.get(6).path("value").asLong()).isEqualTo(4);
        assertThat(trend.get(5).path("value").asLong()).isEqualTo(2);

        JsonNode mixed = body(get(DASHBOARD + "/figure/revenue", OWNER_TOKEN));
        assertThat(mixed.path("count").asLong()).isEqualTo(3);
        assertThat(mixed.has("total")).isFalse();
        JsonNode dollars = body(get(DASHBOARD + "/figure/revenue?currency=USD", OWNER_TOKEN));
        assertThat(dollars.path("count").asLong()).isEqualTo(1);
        assertThat(dollars.path("total").asLong()).isEqualTo(9000);
        assertThat(dollars.path("currency").asString()).isEqualTo("USD");
    }

    // --- data ---

    private void member(String name, String locationId, String state, String createdAt) {
        String id = new ObjectId().toHexString();
        members.put(name, id);
        mongoTemplate.insert(Member.builder()
                .id(id)
                .name(name)
                .homeLocationId(locationId)
                .state(state)
                .createdAt(Instant.parse(createdAt))
                .build());
    }

    private void trial(String name, String locationId, String startsOn) {
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get(name))
                .planId(new ObjectId().toHexString())
                .soldAtLocationId(locationId)
                .startsOn(LocalDate.parse(startsOn))
                .state(Membership.TRIAL)
                .build());
    }

    private void openMembership(String name, String locationId) {
        String plan = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(plan)
                .name("Monthly")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(locationId))
                .anyOpenHours(true)
                .active(true)
                .build());
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get(name))
                .planId(plan)
                .soldAtLocationId(locationId)
                .startsOn(LocalDate.parse("2026-01-01"))
                .state(Membership.ACTIVE)
                .build());
    }

    private String timetableClass(String locationId, String name) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(TimetableClass.builder()
                .id(id)
                .locationId(locationId)
                .name(name)
                .weekday(7)
                .startsAt("18:00")
                .durationMinutes(60)
                .capacity(20)
                .build());
        return id;
    }

    private String session(String classId, String locationId, Instant startsAt, String state, int booked) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(ClassSession.builder()
                .id(id)
                .classId(classId)
                .locationId(locationId)
                .startsAt(startsAt)
                .endsAt(startsAt.plus(Duration.ofHours(1)))
                .capacity(20)
                .booked(booked)
                .state(state)
                .build());
        return id;
    }

    private void attend(String name, String sessionId, String locationId, LocalDate day) {
        mongoTemplate.insert(Attendance.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get(name))
                .sessionId(sessionId)
                .locationId(locationId)
                .at(day.atTime(9, 0).atZone(java.time.ZoneOffset.UTC).toInstant())
                .sessionDate(day)
                .method(Attendance.ROLL_CALL)
                .opId(new ObjectId().toHexString())
                .build());
    }

    private void payment(String name, String locationId, int amount, String status, String at) {
        payment(name, locationId, amount, status, at, "EUR");
    }

    private void payment(String name, String locationId, int amount, String status, String at, String currency) {
        mongoTemplate.insert(GymPayment.builder()
                .id(new ObjectId().toHexString())
                .membershipId(new ObjectId().toHexString())
                .memberId(members.get(name))
                .locationId(locationId)
                .processor(GymPayment.PROCESSOR_NONE)
                .method(GymPayment.CASH)
                .amount(amount)
                .currency(currency)
                .status(status)
                .at(Instant.parse(at))
                .build());
    }

    private long rollup(String locationId, LocalDate day) {
        MetricRollup rollup = mongoTemplate.findOne(
                Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("day")
                        .is(day)
                        .and("metric")
                        .is("checkIns")),
                MetricRollup.class);
        return rollup == null ? -1 : rollup.getValue();
    }

    // --- switches ---

    private void switchOn(String feature) {
        putFeature(feature, "{\"scope\":\"allLocations\",\"version\":%d}");
    }

    private void switchOff(String feature) {
        putFeature(feature, "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}");
    }

    /** The Gym switch's version is on the Members and Timetable rows, which follow it. */
    private void putFeature(String feature, String bodyTemplate) {
        JsonNode list = body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN));
        long version = 0;
        for (JsonNode row : list) {
            if (feature.equals(row.path("feature").asString())
                    || feature.equals(row.path("follows").asString())) {
                version = row.path("version").asLong(0);
            }
        }
        ResponseEntity<String> saved = exchange(
                HttpMethod.PUT, ApiRoutes.FEATURE_ADMIN + "/" + feature, bodyTemplate.formatted(version), OWNER_TOKEN);
        assertThat(saved.getStatusCode()).as(feature + " " + saved.getBody()).isEqualTo(HttpStatus.OK);
        featureFlags.evict();
    }

    // --- reading ---

    private static long value(JsonNode dashboard, String key) {
        return figure(dashboard, key).path("value").asLong();
    }

    private static JsonNode figure(JsonNode dashboard, String key) {
        for (JsonNode figure : dashboard.path("figures")) {
            if (key.equals(figure.path("key").asString())) {
                return figure;
            }
        }
        throw new AssertionError("No figure " + key + " in " + dashboard);
    }

    private static List<String> keys(JsonNode dashboard) {
        List<String> keys = new ArrayList<>();
        dashboard.path("figures").forEach(figure -> keys.add(figure.path("key").asString()));
        return keys;
    }

    private static JsonNode sessionRow(JsonNode dashboard, String locationId) {
        for (JsonNode row : dashboard.path("sessions")) {
            if (locationId.equals(row.path("locationId").asString())) {
                return row;
            }
        }
        throw new AssertionError("No session at " + locationId + " in " + dashboard);
    }

    private static long sum(JsonNode drill) {
        long total = 0;
        for (JsonNode row : drill.path("rows")) {
            total += row.path("amount").asLong();
        }
        return total;
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return exchange(HttpMethod.POST, path, json, token);
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        if (json != null) {
            return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, method, new HttpEntity<>(headers), String.class);
    }
}
