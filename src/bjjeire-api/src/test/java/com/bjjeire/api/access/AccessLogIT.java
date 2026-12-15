package com.bjjeire.api.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The owner sees every entry and chooses whether a non-class entry counts as attendance ({@code #9262}). */
class AccessLogIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String MEMBER = "c10000000000000000000001";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    @Tag("#9262")
    void shouldLogEveryAttemptAndCountANonClassEntryOnlyWhenTheOwnerSaysSo() {
        accessOn();
        openMember();
        JsonNode paired = pair();
        String token = paired.path("deviceToken").asString();
        String code = codeFor(token);

        JsonNode session = body(checkIn(token, code, "c10000000000000000000021", "op-class"));
        assertThat(session.path("outcome").asString()).isEqualTo("allowed");
        assertThat(mongoTemplate.count(new Query(), Attendance.class)).isEqualTo(1);

        JsonNode entry = body(checkIn(token, code, null, "op-entry"));
        assertThat(entry.path("outcome").asString()).isEqualTo("allowed");
        assertThat(entry.path("attendanceId").isNull()
                        || entry.path("attendanceId").isMissingNode())
                .isTrue();
        assertThat(mongoTemplate.count(new Query(), Attendance.class)).isEqualTo(1);

        ResponseEntity<String> saved = put(
                ApiRoutes.ACCESS + "/admin/settings",
                "{\"countEntriesAsAttendance\":true,\"pastDueRefuses\":true,\"pastDueRefuseAfterDays\":7,\"version\":0}",
                OWNER_TOKEN);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode counted = body(checkIn(token, code, null, "op-counted"));
        assertThat(counted.path("attendanceId").isNull()).isFalse();
        assertThat(mongoTemplate.count(new Query(), Attendance.class)).isEqualTo(2);

        assertThat(get(ApiRoutes.ACCESS + "/admin/log", COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        JsonNode log = body(get(ApiRoutes.ACCESS + "/admin/log", OWNER_TOKEN));
        assertThat(log.path("data")).hasSize(3);
        JsonNode first = log.path("data").get(0);
        assertThat(first.path("memberName").asString()).isEqualTo("Aoife Byrne");
        assertThat(first.path("checkInPointName").asString()).isEqualTo("Front door");
        assertThat(first.path("at").asString()).isEqualTo(FIXED_NOW.toString());
        assertThat(first.path("checkInPointId").asString())
                .isEqualTo(paired.path("id").asString());
    }

    private void openMember() {
        mongoTemplate.insert(Member.builder()
                .id(MEMBER)
                .name("Aoife Byrne")
                .homeLocationId(HERE)
                .state(Member.ACTIVE)
                .build());
        mongoTemplate.insert(MembershipPlan.builder()
                .id("c10000000000000000000011")
                .name("Monthly")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .anyOpenHours(true)
                .active(true)
                .build());
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(MEMBER)
                .planId("c10000000000000000000011")
                .soldAtLocationId(HERE)
                .state(Membership.ACTIVE)
                .build());
        mongoTemplate.insert(com.bjjeire.api.timetable.ClassSession.builder()
                .id("c10000000000000000000021")
                .locationId(HERE)
                .startsAt(FIXED_NOW)
                .endsAt(FIXED_NOW.plusSeconds(3600))
                .state(com.bjjeire.api.timetable.ClassSession.SCHEDULED)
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

    private String codeFor(String token) {
        for (JsonNode code :
                body(get(ApiRoutes.ATTENDANCE + "/kiosk/today", token)).path("codes")) {
            if (MEMBER.equals(code.path("memberId").asString())) {
                return code.path("code").asString();
            }
        }
        throw new AssertionError("No code");
    }

    private ResponseEntity<String> checkIn(String token, String code, String sessionId, String opId) {
        String session = sessionId == null ? "" : ",\"sessionId\":\"%s\"".formatted(sessionId);
        String json = "{\"code\":\"%s\"%s,\"opId\":\"%s\",\"at\":\"%s\"}".formatted(code, session, opId, FIXED_NOW);
        return post(ApiRoutes.ATTENDANCE + "/kiosk/check-in", json, token);
    }

    private void accessOn() {
        assertThat(putFeature("Attendance").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(putFeature("FacilityAccess").getStatusCode()).isEqualTo(HttpStatus.OK);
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
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
