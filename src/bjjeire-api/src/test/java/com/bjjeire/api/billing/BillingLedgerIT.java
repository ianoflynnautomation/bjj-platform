package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.web.ProblemTypes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * S2's hand payments are ledger records with {@code processor = none}: Billing reads them without a migration.
 * Switching Billing off where members pay automatically needs the owner to confirm the impact (T109, ADR-0033).
 */
class BillingLedgerIT extends BillingIntegrationTest {
    @Test
    @Tag("#9215")
    void shouldShowHandPaymentsInTheBillingHistoryAfterBillingIsSwitchedOn() {
        assertThat(putFeature("Gym", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        String planId = monthlyPlan(7900, null);
        String memberId = body(post(ApiRoutes.MEMBER + "/admin", """
                        {"name":"Cian Moran","email":"cian@example.test","homeLocationId":"%s","planId":"%s"}
                        """.formatted(HERE, planId), OWNER_TOKEN))
                .path("id")
                .asString();
        String membershipId = membershipOf(memberId).path("id").asString();
        assertThat(post(ApiRoutes.MEMBER + "/admin/" + memberId + "/payment", """
                                {"membershipId":"%s","amount":7900,"paidOn":"2026-05-31","method":"bankTransfer"}
                                """.formatted(membershipId), OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(putFeature("Billing", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode history = history(memberId);

        assertThat(history.path("payments")).singleElement().satisfies(payment -> {
            assertThat(payment.path("processor").asString()).isEqualTo(Payment.PROCESSOR_NONE);
            assertThat(payment.path("method").asString()).isEqualTo(Payment.BANK_TRANSFER);
            assertThat(payment.path("amount").asInt()).isEqualTo(7900);
            assertThat(payment.path("status").asString()).isEqualTo(Payment.SUCCEEDED);
        });
    }

    @Test
    void shouldAskTheOwnerToConfirmBeforeSwitchingOffBillingWithAutopayMembers() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        joinedAndPaid(planId, "Ella Burke", "ella@example.test");

        ResponseEntity<String> refused = putFeature("Billing", "off");

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refused).path("type").asString()).isEqualTo(ProblemTypes.FEATURE_OFF_IMPACT.toString());
        assertThat(body(refused).path("impact").get(0).asString()).contains("1 membership");

        ResponseEntity<String> confirmed = put(
                ApiRoutes.FEATURE_ADMIN + "/Billing",
                "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}".formatted(featureVersion("Billing")),
                OWNER_TOKEN);
        assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mongoTemplate.findAll(Invoice.class))
                .as("switching off deletes nothing")
                .hasSize(1);
    }
}
