package com.bjjeire.api.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Role and location rules for members, plans and the timetable. Contact details follow FR-001b. */
class GymStaffAccessIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "cccccccccccccccccccccccc";
    private static final String MISSING = "000000000000000000000099";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Map<StaffRole, String> TOKENS = Map.of(
            StaffRole.OWNER, OWNER_TOKEN,
            StaffRole.MANAGER, MANAGER_TOKEN,
            StaffRole.COACH, COACH_TOKEN,
            StaffRole.FRONT_DESK, FRONT_DESK_TOKEN);

    @BeforeEach
    void gymOn() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/Gym", "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldApplyTheRoleMatrixToMemberPlanAndTimetableRoutes() {
        List<String> failures = new ArrayList<>();
        for (Call call : calls()) {
            for (StaffRole role : StaffRole.values()) {
                ResponseEntity<String> response = exchange(call.method(), call.path(), call.body(), TOKENS.get(role));
                int status = response.getStatusCode().value();
                if (call.permission().permits(role)) {
                    if (status == 401 || status == 403 && roleRefusal(response)) {
                        failures.add(role + " refused " + call.method() + " " + call.path());
                    }
                } else if (status != 403 || !roleRefusal(response)) {
                    failures.add(role + " not refused by role " + call.method() + " " + call.path() + ": " + status);
                }
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    void shouldRefuseAMemberAtALocationTheCallerDoesNotWorkAt() {
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("New York Open")
                .timeZone("America/New_York")
                .currency("USD")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        String body = memberAt(THERE, "there.member@example.test");

        ResponseEntity<String> refused = post(ApiRoutes.MEMBER + "/admin", body, MANAGER_TOKEN);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body(refused).path("reason").asString()).isEqualTo("location");

        assertThat(post(ApiRoutes.MEMBER + "/admin", body, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void shouldHideContactDetailsFromCoachAndFrontDesk() {
        ResponseEntity<String> created = post(ApiRoutes.MEMBER + "/admin", """
                {"name":"Aoife Byrne","email":"aoife.byrne@example.test","phone":"+353860000001",
                 "dateOfBirth":"1992-04-12","homeLocationId":"%s"}
                """.formatted(HERE), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = body(created).path("id").asString();

        assertContactHidden(get(ApiRoutes.MEMBER + "/admin/" + id, COACH_TOKEN));
        assertContactHidden(get(ApiRoutes.MEMBER + "/admin/" + id, FRONT_DESK_TOKEN));
        assertThat(body(get(ApiRoutes.MEMBER + "/admin/" + id, MANAGER_TOKEN))
                        .path("email")
                        .asString())
                .isEqualTo("aoife.byrne@example.test");
    }

    @Test
    void shouldHidePayerEmailAndLimitTheListToReachableMembers() {
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("New York Open")
                .timeZone("America/New_York")
                .currency("USD")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        String hereId = createdMember(HERE, "here.member@example.test");
        String thereId = createdMember(THERE, "there.member@example.test");

        ResponseEntity<String> hidden = post(
                ApiRoutes.MEMBER + "/admin/payer",
                payer(hereId, "Maeve Here", "maeve.here@example.test"),
                FRONT_DESK_TOKEN);
        assertThat(hidden.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(hidden).path("name").asString()).isEqualTo("Maeve Here");
        assertThat(body(hidden).at("/email").isMissingNode()).isTrue();

        ResponseEntity<String> visible = post(
                ApiRoutes.MEMBER + "/admin/payer",
                payer(thereId, "Maeve There", "maeve.there@example.test"),
                OWNER_TOKEN);
        assertThat(visible.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(visible).path("email").asString()).isEqualTo("maeve.there@example.test");

        JsonNode coach = body(get(ApiRoutes.MEMBER + "/admin/payer", COACH_TOKEN));
        assertThat(coach).hasSize(1);
        assertThat(coach.get(0).path("name").asString()).isEqualTo("Maeve Here");
        assertThat(coach.get(0).at("/email").isMissingNode()).isTrue();

        JsonNode manager = body(get(ApiRoutes.MEMBER + "/admin/payer", MANAGER_TOKEN));
        assertThat(manager).hasSize(1);
        assertThat(manager.get(0).path("email").asString()).isEqualTo("maeve.here@example.test");

        assertThat(body(get(ApiRoutes.MEMBER + "/admin/payer", OWNER_TOKEN))).hasSize(2);
    }

    private static void assertContactHidden(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode member = body(response);
        assertThat(member.path("name").asString()).isEqualTo("Aoife Byrne");
        assertThat(member.at("/email").isMissingNode()).isTrue();
        assertThat(member.at("/phone").isMissingNode()).isTrue();
        assertThat(member.at("/dateOfBirth").isMissingNode()).isTrue();
    }

    private static List<Call> calls() {
        String members = ApiRoutes.MEMBER + "/admin";
        String plans = ApiRoutes.MEMBERSHIP_PLAN + "/admin";
        String timetable = ApiRoutes.TIMETABLE + "/admin";
        return List.of(
                new Call(HttpMethod.GET, members, null, StaffPermission.MEMBER_VIEW),
                new Call(
                        HttpMethod.POST,
                        members,
                        "{\"homeLocationId\":\"" + HERE + "\"}",
                        StaffPermission.MEMBER_MANAGE),
                new Call(
                        HttpMethod.POST,
                        members + "/" + MISSING + "/payment",
                        "{\"membershipId\":\"" + MISSING
                                + "\",\"amount\":1,\"paidOn\":\"2026-05-31\",\"method\":\"cash\"}",
                        StaffPermission.PAYMENT_RECORD),
                new Call(HttpMethod.POST, plans, "{}", StaffPermission.PLAN_MANAGE),
                new Call(HttpMethod.GET, ApiRoutes.MEMBERSHIP + "/admin", null, StaffPermission.MEMBER_MANAGE),
                new Call(HttpMethod.GET, timetable + "/class", null, StaffPermission.TIMETABLE_MANAGE),
                new Call(HttpMethod.POST, timetable + "/class", "{}", StaffPermission.TIMETABLE_MANAGE));
    }

    private static String memberAt(String locationId, String email) {
        return """
                {"name":"Pat There","email":"%s","homeLocationId":"%s"}
                """.formatted(email, locationId);
    }

    private String createdMember(String locationId, String email) {
        ResponseEntity<String> created = post(ApiRoutes.MEMBER + "/admin", memberAt(locationId, email), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private static String payer(String memberId, String name, String email) {
        return """
                {"memberId":"%s","name":"%s","email":"%s","memberIds":["%s"]}
                """.formatted(memberId, name, email, memberId);
    }

    private static boolean roleRefusal(ResponseEntity<String> response) {
        return response.getBody() != null
                && "role".equals(body(response).path("reason").asString());
    }

    private static JsonNode body(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        if (json == null) {
            return get(path, token);
        }
        return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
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

    private record Call(HttpMethod method, String path, String body, StaffPermission permission) {}
}
