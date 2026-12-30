package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.MailMessage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * An owner's discount, a percentage for two periods or an amount for good, taken at joining or applied later by staff.
 * The charge reflects it and the receipt shows it ({@code #9213}).
 */
class BillingDiscountIT extends BillingIntegrationTest {
    @Test
    @Tag("#9213")
    void shouldTakeADiscountAtJoiningForItsPeriodsAndShowItOnTheReceipt() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        ResponseEntity<String> created = post(BILLING_ADMIN + "/discount", """
                {"name":"Spring offer","code":"SPRING10","kind":"percent","value":1000,"periods":2,
                 "planIds":["%s"],"active":true}
                """.formatted(planId), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(post(BILLING_ADMIN + "/discount", """
                        {"name":"Coach deal","kind":"percent","value":5000,"active":true}
                        """, COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        JsonNode joined = body(join(adultJoin(planId, "Roisin Nolan", "roisin@example.test", "spring10"), null));
        String payerId = joined.path("payerId").asString();

        Invoice first = invoicesFor(payerId).getFirst();
        assertThat(first.getTotal()).isEqualTo(7110);
        assertThat(first.getDiscounts()).singleElement().satisfies(applied -> {
            assertThat(applied.name()).isEqualTo("Spring offer");
            assertThat(applied.amount()).isEqualTo(790);
        });
        saveMethod(payerId, "card");
        assertThat(paymentProcessor.charges().getLast().amount()).isEqualTo(7110);
        confirmLastCharge();
        MailMessage receipt = mailer.awaitSent(1).getFirst();
        assertThat(receipt.body())
                .as("the lines add up to the total")
                .contains(" for Roisin Nolan: 79.00 EUR\nSpring offer: -7.90 EUR\nTotal paid: 71.10 EUR\n");

        runOn("2026-06-30");
        assertThat(paymentProcessor.charges().getLast().amount())
                .as("second period")
                .isEqualTo(7110);
        confirmLastCharge();
        runOn("2026-07-30");
        assertThat(paymentProcessor.charges().getLast().amount())
                .as("the two periods are used")
                .isEqualTo(7900);
    }

    @Test
    @Tag("#9213")
    void shouldApplyAnAmountForGoodWhenStaffAddItLater() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        String discountId = body(post(BILLING_ADMIN + "/discount", """
                        {"name":"Student","kind":"amount","value":1500,"active":true}
                        """, MANAGER_TOKEN))
                .path("id")
                .asString();
        JsonNode joined = joinedAndPaid(planId, "Liam Quinn", "liam@example.test");
        String memberId = joined.path("memberIds").get(0).asString();
        String membershipId = joined.path("membershipIds").get(0).asString();

        ResponseEntity<String> applied = post(
                BILLING_ADMIN + "/membership/" + membershipId + "/discount",
                "{\"discountId\":\"%s\"}".formatted(discountId),
                MANAGER_TOKEN);
        assertThat(applied.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post(
                                BILLING_ADMIN + "/membership/" + membershipId + "/discount",
                                "{\"discountId\":\"%s\"}".formatted(discountId),
                                FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        runOn("2026-06-30");
        runOn("2026-07-30");

        assertThat(paymentProcessor.charges())
                .extracting(PaymentProcessor.ChargeRequest::amount)
                .containsExactly(7900, 6400, 6400);
        JsonNode history = history(memberId);
        assertThat(history.path("invoices")
                        .get(1)
                        .path("discounts")
                        .get(0)
                        .path("name")
                        .asString())
                .isEqualTo("Student");
    }

    @Test
    @Tag("#9213")
    void shouldRefuseACodeThatDoesNotExist() {
        billingOn();
        String planId = monthlyPlan(7900, null);

        ResponseEntity<String> refused = join(adultJoin(planId, "Aine Kelly", "aine@example.test", "NOPE"), null);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(refused.getBody()).contains("DISCOUNT_UNKNOWN");
        assertThat(mongoTemplate.findAll(Invoice.class)).isEmpty();
    }
}
