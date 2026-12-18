package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * The methods a location turns on are the ones offered. A bank debit stays pending until the processor reports success,
 * which can take days, and the billing run does not retry it meanwhile (T108, FR-016).
 */
class BillingMethodsIT extends BillingIntegrationTest {
    @Test
    @Tag("#9211")
    void shouldOfferTheLocationsMethodsAndKeepADebitPendingUntilTheProcessorReportsIt() {
        billingOn();
        String settings = """
                {"pricesIncludeTax":true,"taxRates":{},"retryDays":[1,3,5,7],"methods":["card","sepaDebit"]}
                """;
        assertThat(put(BILLING_ADMIN + "/settings/" + HERE, settings, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<String> saved = put(BILLING_ADMIN + "/settings/" + HERE, settings, OWNER_TOKEN);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(get(BILLING_ADMIN + "/settings/" + HERE, OWNER_TOKEN))
                        .path("methods")
                        .toString())
                .isEqualTo("[\"card\",\"sepaDebit\"]");
        String planId = monthlyPlan(7900, null);

        JsonNode joined = body(join(adultJoin(planId, "Fionn Hayes", "fionn@example.test", null), null));
        String payerId = joined.path("payerId").asString();
        assertThat(paymentProcessor.setups().getLast().methods()).containsExactly(Payment.CARD, Payment.SEPA_DEBIT);

        saveMethod(payerId, "sepa_debit");
        PaymentProcessor.ChargeRequest charge = paymentProcessor.charges().getLast();
        assertThat(charge.method()).isEqualTo(Payment.SEPA_DEBIT);
        Payment pending = mongoTemplate.findById(charge.paymentId(), Payment.class);
        assertThat(pending.getStatus()).isEqualTo(Payment.PENDING);
        assertThat(pending.getMethod()).isEqualTo(Payment.SEPA_DEBIT);

        runOn("2026-06-02");
        runOn("2026-06-04");
        Invoice first = invoicesFor(payerId).getFirst();
        assertThat(first.getStatus()).isEqualTo(Invoice.OPEN);
        assertThat(first.getNextAttemptOn())
                .as("no retry while the debit is pending")
                .isNull();
        assertThat(paymentProcessor.charges()).hasSize(1);

        confirm(charge.paymentId(), "pi_sepa");
        assertThat(mongoTemplate.findById(first.getId(), Invoice.class).getStatus())
                .isEqualTo(Invoice.PAID);
    }

    @Test
    @Tag("#9211")
    void shouldRefuseMethodsThePlatformDoesNotTakeOnline() {
        billingOn();

        ResponseEntity<String> refused = put(BILLING_ADMIN + "/settings/" + HERE, """
                {"pricesIncludeTax":true,"taxRates":{},"retryDays":[1,3],"methods":["cash"]}
                """, OWNER_TOKEN);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(refused.getBody()).contains("METHOD_NOT_SUPPORTED");

        ResponseEntity<String> badDays = put(BILLING_ADMIN + "/settings/" + HERE, """
                {"pricesIncludeTax":true,"taxRates":{},"retryDays":[3,1],"methods":["card"]}
                """, OWNER_TOKEN);
        assertThat(badDays.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
