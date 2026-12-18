package com.bjjeire.api.membership;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.web.ProblemTypes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * With Billing off, staff add a member on a plan and record cash. The unpaid list updates and no processor is called
 * ({@code #9210}).
 */
class MemberManualPaymentIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    @Tag("#9210")
    void shouldRecordCashAndClearTheUnpaidListWhenBillingIsOff() {
        gymOn();
        String planId = createPlan();
        ResponseEntity<String> created = post(ApiRoutes.MEMBER + "/admin", """
                {"name":"Aoife Byrne","email":"aoife.byrne@example.test","homeLocationId":"%s","planId":"%s"}
                """.formatted(HERE, planId), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode member = body(created);
        String memberId = member.path("id").asString();
        assertThat(member.path("state").asString()).isEqualTo("active");

        JsonNode membership = membershipOf(memberId);
        assertThat(membership.path("state").asString()).isEqualTo("active");
        assertThat(membership.path("billingMode").asString()).isEqualTo("manual");
        assertThat(unpaidIds()).contains(memberId);
        assertThat(paymentGateway.checkouts()).isEmpty();
        assertThat(shopPaymentGateway.checkouts()).isEmpty();
        assertThat(connectGateway.created()).isEmpty();
        assertThat(connectGateway.fetches()).isEmpty();

        ResponseEntity<String> paid = post(
                ApiRoutes.MEMBER + "/admin/" + memberId + "/payment",
                """
                {"membershipId":"%s","amount":7900,"paidOn":"2026-05-31","method":"cash"}
                """.formatted(membership.path("id").asString()),
                OWNER_TOKEN);
        assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode payment = body(paid);
        assertThat(payment.path("method").asString()).isEqualTo("cash");
        assertThat(payment.path("processor").asString()).isEqualTo("none");
        assertThat(payment.path("status").asString()).isEqualTo("succeeded");
        assertThat(payment.path("amount").asInt()).isEqualTo(7900);
        assertThat(paid.getBody()).doesNotContain("clientSecret");
        assertThat(unpaidIds()).doesNotContain(memberId);
        assertThat(paymentGateway.checkouts()).isEmpty();
        assertThat(shopPaymentGateway.checkouts()).isEmpty();
        assertThat(connectGateway.created()).isEmpty();
        assertThat(connectGateway.fetches()).isEmpty();
    }

    @Test
    void shouldRefuseAHandPaymentWhenBillingIsOn() {
        gymOn();
        assertThat(putFeature("Billing").getStatusCode()).isEqualTo(HttpStatus.OK);
        String planId = createPlan();
        String memberId = body(post(ApiRoutes.MEMBER + "/admin", """
                        {"name":"Niamh Kelly","email":"niamh.kelly@example.test","homeLocationId":"%s","planId":"%s"}
                        """.formatted(HERE, planId), OWNER_TOKEN))
                .path("id")
                .asString();
        String membershipId = membershipOf(memberId).path("id").asString();

        ResponseEntity<String> refused =
                post(ApiRoutes.MEMBER + "/admin/" + memberId + "/payment", """
                {"membershipId":"%s","amount":7900,"paidOn":"2026-05-31","method":"cash"}
                """.formatted(membershipId), OWNER_TOKEN);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refused).path("type").asString()).isEqualTo(ProblemTypes.BILLING_ON.toString());
        assertThat(mongoTemplate.findAll(Payment.class))
                .noneMatch(payment -> Payment.SUCCEEDED.equals(payment.getStatus()));
        assertThat(paymentGateway.checkouts()).isEmpty();
        assertThat(shopPaymentGateway.checkouts()).isEmpty();
        assertThat(connectGateway.created()).isEmpty();
        assertThat(connectGateway.fetches()).isEmpty();
    }

    private String createPlan() {
        ResponseEntity<String> created =
                post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                {"name":"Monthly","kind":"recurring","locationIds":["%s"],
                 "prices":[{"locationId":"%s","amount":7900,"currency":"EUR"}],
                 "period":"month","trialDays":0,"anyOpenHours":false,"active":true}
                """.formatted(HERE, HERE), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private JsonNode membershipOf(String memberId) {
        ResponseEntity<String> listed = get(ApiRoutes.MEMBERSHIP + "/admin?memberId=" + memberId, OWNER_TOKEN);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(listed).path("data").get(0);
    }

    private java.util.List<String> unpaidIds() {
        ResponseEntity<String> listed = get(ApiRoutes.MEMBER + "/admin?unpaid=true", OWNER_TOKEN);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (JsonNode row : body(listed).path("data")) {
            ids.add(row.path("id").asString());
        }
        return ids;
    }

    private void gymOn() {
        assertThat(putFeature("Gym").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> putFeature(String feature) {
        return put(ApiRoutes.FEATURE_ADMIN + "/" + feature, "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN);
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
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
