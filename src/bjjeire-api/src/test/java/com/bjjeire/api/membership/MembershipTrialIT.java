package com.bjjeire.api.membership;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A trial becomes active when its days are over, and cancelling one that is still running ends it in one step. */
class MembershipTrialIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @BeforeEach
    void gymOn() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/Gym", "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldActivateATrialOnceItsEndDayHasArrived() {
        String planId = trialPlan();
        String memberId = member("elapsed.trial@example.test");

        ResponseEntity<String> opened =
                post(ApiRoutes.MEMBERSHIP + "/admin", """
                {"memberId":"%s","planId":"%s","soldAtLocationId":"%s","startsOn":"2026-05-24"}
                """.formatted(memberId, planId, HERE), OWNER_TOKEN);

        assertThat(opened.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode membership = body(opened);
        assertThat(membership.path("state").asString()).isEqualTo(Membership.ACTIVE);
        assertThat(membership.at("/endsOn").isMissingNode()).isTrue();
        assertThat(membershipOf(memberId).path("state").asString()).isEqualTo(Membership.ACTIVE);
    }

    @Test
    void shouldCancelARunningTrialInOneStepWithoutNotice() {
        String planId = trialPlan();
        String memberId = member("running.trial@example.test");

        ResponseEntity<String> opened =
                post(ApiRoutes.MEMBERSHIP + "/admin", """
                {"memberId":"%s","planId":"%s","soldAtLocationId":"%s","startsOn":"2026-05-31"}
                """.formatted(memberId, planId, HERE), OWNER_TOKEN);
        assertThat(opened.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode trial = body(opened);
        assertThat(trial.path("state").asString()).isEqualTo(Membership.TRIAL);
        assertThat(trial.path("endsOn").asString()).isEqualTo("2026-06-07");
        assertThat(membershipOf(memberId).path("state").asString()).isEqualTo(Membership.TRIAL);

        ResponseEntity<String> cancelled = post(
                ApiRoutes.MEMBERSHIP + "/admin/" + trial.path("id").asString() + "/cancel",
                "{\"version\":0}",
                OWNER_TOKEN);

        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode ended = body(cancelled);
        assertThat(ended.path("state").asString()).isEqualTo(Membership.CANCELLED);
        assertThat(ended.path("endsOn").asString()).isEqualTo("2026-05-31");
    }

    private String trialPlan() {
        ResponseEntity<String> created =
                post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                {"name":"Trial month","kind":"recurring","locationIds":["%s"],
                 "prices":[{"locationId":"%s","amount":7900,"currency":"EUR"}],
                 "period":"month","trialDays":7,"anyOpenHours":false,
                 "cancellation":{"noticeDays":14},"active":true}
                """.formatted(HERE, HERE), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private String member(String email) {
        ResponseEntity<String> created = post(ApiRoutes.MEMBER + "/admin", """
                {"name":"Trial Member","email":"%s","homeLocationId":"%s"}
                """.formatted(email, HERE), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private JsonNode membershipOf(String memberId) {
        ResponseEntity<String> listed = get(ApiRoutes.MEMBERSHIP + "/admin?memberId=" + memberId, OWNER_TOKEN);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(listed).path("data").get(0);
    }

    private static JsonNode body(ResponseEntity<String> response) {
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
