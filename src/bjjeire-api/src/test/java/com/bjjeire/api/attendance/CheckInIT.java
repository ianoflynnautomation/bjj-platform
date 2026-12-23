package com.bjjeire.api.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.access.AccessEvent;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.AccessWindow;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One attendance however the member is checked in, and a refusal says why ({@code #9220}, {@code #9221}). A tablet
 * token checks in and nothing else.
 */
class CheckInIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String MEMBER = "c10000000000000000000001";
    private static final String PLAN = "c10000000000000000000011";
    private static final String SESSION = "c10000000000000000000021";
    private static final String CLASS = "c10000000000000000000099";
    private static final byte[] CODE_KEY = "test-attendance-code-key-32bytes".getBytes(StandardCharsets.UTF_8);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    @Tag("#9220")
    void shouldRecordOneAttendanceHoweverTheMemberChecksInAndIgnoreARepeatedAttempt() {
        accessOn();
        openMember(true);
        String token = pair().path("deviceToken").asString();
        String code = codeFor(token, MEMBER);

        JsonNode first = body(checkIn(token, code, SESSION, "op-code"));
        assertThat(first.path("outcome").asString()).isEqualTo("allowed");
        assertThat(first.path("memberName").asString()).isEqualTo("Aoife Byrne");
        assertThat(absent(first, "reason")).isTrue();
        String attendanceId = first.path("attendanceId").asString();

        JsonNode repeated = body(checkIn(token, code, SESSION, "op-code"));
        assertThat(repeated.path("attendanceId").asString()).isEqualTo(attendanceId);
        assertThat(attendances()).isEqualTo(1);

        String rotating = MEMBER + "." + RotatingCodes.code(CODE_KEY, MEMBER, FIXED_NOW);
        assertThat(body(checkIn(token, rotating, SESSION, "op-kiosk"))
                        .path("outcome")
                        .asString())
                .isEqualTo("allowed");
        String appCode = RotatingCodes.code(CODE_KEY, MEMBER, FIXED_NOW);
        ResponseEntity<String> app =
                post(ApiRoutes.ME_CHECK_IN, checkInJson(appCode, SESSION, "op-app"), accountToken("aoife-athlete"));
        assertThat(body(app).path("outcome").asString()).isEqualTo("allowed");
        ResponseEntity<String> roll = post(
                ApiRoutes.ATTENDANCE + "/admin/roll-call",
                "{\"sessionId\":\"%s\",\"memberIds\":[\"%s\"],\"opId\":\"op-roll\"}".formatted(SESSION, MEMBER),
                FRONT_DESK_TOKEN);
        assertThat(body(roll).get(0).path("outcome").asString()).isEqualTo("allowed");

        assertThat(attendances()).isEqualTo(1);
        assertThat(mongoTemplate.findAll(Attendance.class).get(0).getMethod()).isEqualTo(Attendance.CODE);
        assertThat(mongoTemplate.count(new Query(), AccessEvent.class)).isEqualTo(4);
        assertThat(putFeature("Gym").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get(ApiRoutes.MEMBER + "/admin", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9220")
    void shouldRefuseARevokedTabletAndRefuseACoachWhoTriesToPairOne() {
        attendanceOn();
        JsonNode paired = pair();
        ResponseEntity<String> coach = post(
                ApiRoutes.ATTENDANCE + "/kiosk/pair",
                "{\"locationId\":\"%s\",\"name\":\"Side door\"}".formatted(HERE),
                COACH_TOKEN);
        assertThat(coach.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<String> revoked = post(
                ApiRoutes.ATTENDANCE + "/admin/point/" + paired.path("id").asString() + "/revoke", "{}", OWNER_TOKEN);
        assertThat(revoked.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        ResponseEntity<String> again = checkIn(paired.path("deviceToken").asString(), "anything", null, "op-revoked");
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Tag("#9221")
    void shouldRefuseWithTheReasonAndRecordAStaffOverride() {
        accessOn();
        openMember(false);
        String token = pair().path("deviceToken").asString();
        String code = codeFor(token, MEMBER);

        JsonNode refused = body(checkIn(token, code, SESSION, "op-hours"));
        assertThat(refused.path("outcome").asString()).isEqualTo("refused");
        assertThat(refused.path("reason").asString()).isEqualTo("outsideHours");
        assertThat(absent(refused, "memberName")).isTrue();
        assertThat(attendances()).isZero();

        ResponseEntity<String> missing = post(
                ApiRoutes.ATTENDANCE + "/admin/" + refused.path("accessEventId").asString() + "/override",
                "{\"reason\":\"\"}",
                OWNER_TOKEN);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missing.getBody()).contains("\"field\":\"Reason\"");

        JsonNode overridden = body(post(
                ApiRoutes.ATTENDANCE + "/admin/" + refused.path("accessEventId").asString() + "/override",
                "{\"reason\":\"Coach let them in\"}",
                OWNER_TOKEN));
        assertThat(overridden.path("outcome").asString()).isEqualTo("overridden");
        assertThat(attendances()).isEqualTo(1);
        Attendance stored = mongoTemplate.findAll(Attendance.class).get(0);
        assertThat(stored.getMethod()).isEqualTo(Attendance.FRONT_DESK);
        assertThat(stored.getOverride().getReason()).isEqualTo("Coach let them in");
        assertThat(stored.getOverride().getBy()).isEqualTo(OWNER_LOGIN_ID);
        AccessEvent original =
                mongoTemplate.findById(refused.path("accessEventId").asString(), AccessEvent.class);
        assertThat(original.getOutcome()).isEqualTo("refused");
        assertThat(original.getReason()).isEqualTo("outsideHours");
    }

    @Test
    @Tag("#9221")
    void shouldRefuseFrozenPastDueCancelledUnknownAndUncoveredMembers() {
        accessOn();
        String token = pair().path("deviceToken").asString();

        openMember(true);
        String code = codeFor(token, MEMBER);
        mongoTemplate.updateFirst(
                Query.query(org.springframework.data.mongodb.core.query.Criteria.where("memberId")
                        .is(MEMBER)),
                org.springframework.data.mongodb.core.query.Update.update("state", Membership.FROZEN),
                Membership.class);
        assertThat(reason(token, code, "op-frozen")).isEqualTo("frozen");

        setMembership(Membership.PAST_DUE, "2026-05-24");
        assertThat(reason(token, code, "op-due")).isEqualTo("pastDue");

        setMembership(Membership.CANCELLED, null);
        assertThat(reason(token, code, "op-cancelled")).isEqualTo("cancelled");

        mongoTemplate.updateFirst(
                new Query(),
                org.springframework.data.mongodb.core.query.Update.update(
                        "locationIds", List.of("dddddddddddddddddddddddd")),
                MembershipPlan.class);
        setMembership(Membership.ACTIVE, null);
        assertThat(reason(token, code, "op-uncovered")).isEqualTo("notCovered");

        JsonNode unknown = body(checkIn(token, "not-a-real-code", SESSION, "op-unknown"));
        assertThat(unknown.path("reason").asString()).isEqualTo("unknownCode");
        assertThat(absent(unknown, "memberId")).isTrue();
        ResponseEntity<String> cannot = post(
                ApiRoutes.ATTENDANCE + "/admin/" + unknown.path("accessEventId").asString() + "/override",
                "{\"reason\":\"No\"}",
                OWNER_TOKEN);
        assertThat(cannot.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9221")
    void shouldRejectACheckInTimeOutsideTheLastDay() {
        accessOn();
        openMember(true);
        String token = pair().path("deviceToken").asString();
        String at = FIXED_NOW.minus(Duration.ofHours(25)).toString();
        ResponseEntity<String> response = post(
                ApiRoutes.ATTENDANCE + "/kiosk/check-in",
                "{\"code\":\"anything\",\"opId\":\"op-old\",\"at\":\"%s\"}".formatted(at),
                token);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("\"field\":\"At\"");
    }

    @Test
    @Tag("#9260")
    void shouldLetAMemberInAtTheTabletWithTheCodeTheirPhoneShows() {
        accessOn();
        openMember(true);
        String token = pair().path("deviceToken").asString();
        String shown = body(get(ApiRoutes.ME_CHECK_IN, accountToken("aoife-athlete")))
                .path("code")
                .asString();

        JsonNode atTablet = body(checkIn(token, shown, SESSION, "op-phone"));
        assertThat(atTablet.path("outcome").asString()).isEqualTo("allowed");
        assertThat(atTablet.path("memberName").asString()).isEqualTo("Aoife Byrne");

        JsonNode inApp =
                body(post(ApiRoutes.ME_CHECK_IN, checkInJson(shown, SESSION, "op-app"), accountToken("aoife-athlete")));
        assertThat(inApp.path("outcome").asString()).isEqualTo("allowed");
        assertThat(attendances()).isEqualTo(1);
    }

    @Test
    @Tag("#9261")
    void shouldRefuseThePhoneCodeForTheHoursAndNotAsAnUnknownCode() {
        accessOn();
        openMember(false);
        String token = pair().path("deviceToken").asString();
        String shown = body(get(ApiRoutes.ME_CHECK_IN, accountToken("aoife-athlete")))
                .path("code")
                .asString();

        assertThat(reason(token, shown, "op-phone-hours")).isEqualTo("outsideHours");
    }

    @Test
    @Tag("#9220")
    void shouldNameTheClassOnAnAttendanceAndListOneMembersHistory() {
        accessOn();
        openMember(true);
        mongoTemplate.insert(TimetableClass.builder()
                .id(CLASS)
                .locationId(HERE)
                .name("Fundamentals")
                .build());
        String token = pair().path("deviceToken").asString();
        String code = codeFor(token, MEMBER);
        body(checkIn(token, code, SESSION, "op-one"));
        body(checkIn(token, code, SESSION, "op-two"));

        JsonNode history = body(get(ApiRoutes.ATTENDANCE + "/admin?memberId=" + MEMBER, COACH_TOKEN));
        assertThat(history.path("data").size()).isEqualTo(1);
        JsonNode row = history.path("data").get(0);
        assertThat(row.path("className").asString()).isEqualTo("Fundamentals");
        assertThat(java.time.Instant.parse(row.path("startsAt").asString()))
                .isEqualTo(FIXED_NOW.plus(Duration.ofHours(18)));

        JsonNode other = body(get(ApiRoutes.ATTENDANCE + "/admin?memberId=c10000000000000000000002", COACH_TOKEN));
        assertThat(other.path("data").size()).isZero();
        assertThat(get(ApiRoutes.ATTENDANCE + "/admin?memberId=nope", COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9221")
    void shouldListARefusalToTheFrontDeskUntilTheMemberIsLetIn() {
        accessOn();
        openMember(false);
        mongoTemplate.insert(TimetableClass.builder()
                .id(CLASS)
                .locationId(HERE)
                .name("Fundamentals")
                .build());
        String token = pair().path("deviceToken").asString();
        String code = codeFor(token, MEMBER);
        body(checkIn(token, code, SESSION, "op-first"));
        String latest = body(checkIn(token, code, SESSION, "op-second"))
                .path("accessEventId")
                .asString();
        body(checkIn(token, "not-a-real-code", SESSION, "op-unknown"));

        JsonNode refusals = body(get(ApiRoutes.ATTENDANCE + "/admin/refusal", FRONT_DESK_TOKEN));
        assertThat(refusals.size()).isEqualTo(1);
        assertThat(refusals.get(0).path("id").asString()).isEqualTo(latest);
        assertThat(refusals.get(0).path("memberName").asString()).isEqualTo("Aoife Byrne");
        assertThat(refusals.get(0).path("className").asString()).isEqualTo("Fundamentals");
        assertThat(refusals.get(0).path("reason").asString()).isEqualTo("outsideHours");

        body(post(
                ApiRoutes.ATTENDANCE + "/admin/" + latest + "/override",
                "{\"reason\":\"Paid at the desk\"}",
                FRONT_DESK_TOKEN));
        assertThat(body(get(ApiRoutes.ATTENDANCE + "/admin/refusal", FRONT_DESK_TOKEN))
                        .size())
                .isZero();
        JsonNode list = body(get(ApiRoutes.ATTENDANCE + "/admin", FRONT_DESK_TOKEN));
        assertThat(list.path("data").get(0).path("className").asString()).isEqualTo("Fundamentals");
        assertThat(list.path("data").get(0).path("overrideReason").asString()).isEqualTo("Paid at the desk");
    }

    @Test
    @Tag("#9221")
    void shouldNotListARefusalOnceFacilityAccessIsOffOrADayHasPassed() {
        accessOn();
        mongoTemplate.insert(AccessEvent.builder()
                .id("c10000000000000000000061")
                .memberId(MEMBER)
                .locationId(HERE)
                .at(FIXED_NOW.minus(Duration.ofHours(25)))
                .outcome(AccessEvent.REFUSED)
                .reason(AccessEvent.FROZEN)
                .opId("op-yesterday")
                .build());
        assertThat(body(get(ApiRoutes.ATTENDANCE + "/admin/refusal", OWNER_TOKEN))
                        .size())
                .isZero();

        mongoTemplate.insert(AccessEvent.builder()
                .id("c10000000000000000000062")
                .memberId(MEMBER)
                .locationId(HERE)
                .at(FIXED_NOW)
                .outcome(AccessEvent.REFUSED)
                .reason(AccessEvent.FROZEN)
                .opId("op-today")
                .build());
        assertThat(body(get(ApiRoutes.ATTENDANCE + "/admin/refusal", OWNER_TOKEN))
                        .size())
                .isEqualTo(1);
        assertThat(put(
                                ApiRoutes.FEATURE_ADMIN + "/FacilityAccess",
                                "{\"scope\":\"off\",\"version\":1,\"confirmImpact\":true}",
                                OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(body(get(ApiRoutes.ATTENDANCE + "/admin/refusal", OWNER_TOKEN))
                        .size())
                .isZero();
    }

    private static boolean absent(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isNull() || value.isMissingNode();
    }

    private String reason(String token, String code, String opId) {
        return body(checkIn(token, code, null, opId)).path("reason").asString();
    }

    private void setMembership(String state, String nextBillingOn) {
        org.springframework.data.mongodb.core.query.Update update =
                org.springframework.data.mongodb.core.query.Update.update("state", state);
        if (nextBillingOn != null) {
            update.set("nextBillingOn", java.time.LocalDate.parse(nextBillingOn));
        }
        mongoTemplate.updateFirst(
                Query.query(org.springframework.data.mongodb.core.query.Criteria.where("memberId")
                        .is(MEMBER)),
                update,
                Membership.class);
    }

    private void openMember(boolean anyOpenHours) {
        mongoTemplate.insert(Member.builder()
                .id(MEMBER)
                .name("Aoife Byrne")
                .homeLocationId(HERE)
                .athleteId("aoife-athlete")
                .state(Member.ACTIVE)
                .build());
        MembershipPlan plan = MembershipPlan.builder()
                .id(PLAN)
                .name("Monthly")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .anyOpenHours(anyOpenHours)
                .active(true)
                .build();
        if (!anyOpenHours) {
            plan.setAccessWindows(List.of(new AccessWindow(HERE, 7, "10:00", "12:00")));
        }
        mongoTemplate.insert(plan);
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(MEMBER)
                .planId(PLAN)
                .soldAtLocationId(HERE)
                .state(Membership.ACTIVE)
                .build());
        mongoTemplate.insert(ClassSession.builder()
                .id(SESSION)
                .locationId(HERE)
                .classId(CLASS)
                .startsAt(FIXED_NOW.plus(Duration.ofHours(18)))
                .endsAt(FIXED_NOW.plus(Duration.ofHours(19)))
                .state(ClassSession.SCHEDULED)
                .build());
    }

    private JsonNode pair() {
        ResponseEntity<String> response = post(
                ApiRoutes.ATTENDANCE + "/kiosk/pair",
                "{\"locationId\":\"%s\",\"name\":\"Front door\"}".formatted(HERE),
                OWNER_TOKEN);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return json(response);
    }

    private String codeFor(String token, String memberId) {
        ResponseEntity<String> today = get(ApiRoutes.ATTENDANCE + "/kiosk/today", token);
        assertThat(today.getStatusCode()).isEqualTo(HttpStatus.OK);
        for (JsonNode code : body(today).path("codes")) {
            if (memberId.equals(code.path("memberId").asString())) {
                return code.path("code").asString();
            }
        }
        throw new AssertionError("No code for " + memberId);
    }

    private ResponseEntity<String> checkIn(String token, String code, String sessionId, String opId) {
        return post(ApiRoutes.ATTENDANCE + "/kiosk/check-in", checkInJson(code, sessionId, opId), token);
    }

    private static String checkInJson(String code, String sessionId, String opId) {
        String session = sessionId == null ? "" : ",\"sessionId\":\"%s\"".formatted(sessionId);
        return "{\"code\":\"%s\"%s,\"opId\":\"%s\",\"at\":\"%s\"}".formatted(code, session, opId, FIXED_NOW);
    }

    private long attendances() {
        return mongoTemplate.count(new Query(), Attendance.class);
    }

    private void accessOn() {
        attendanceOn();
        assertThat(putFeature("FacilityAccess").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private void attendanceOn() {
        assertThat(putFeature("Attendance").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> putFeature(String feature) {
        return put(ApiRoutes.FEATURE_ADMIN + "/" + feature, "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return json(response);
    }

    private static JsonNode json(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.POST, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
