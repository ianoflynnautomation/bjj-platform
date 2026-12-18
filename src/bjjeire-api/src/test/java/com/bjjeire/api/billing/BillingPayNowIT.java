package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.PaymentProcessor.ChargeResult;
import com.bjjeire.api.common.ApiRoutes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

/**
 * A payer pays a failed renewal now on the processor's hosted page, the link {@code #9214} sends. While the page is
 * open the run leaves the invoice alone, so the payer is never charged twice; an abandoned page puts the invoice back
 * on its retry schedule.
 */
class BillingPayNowIT extends BillingIntegrationTest {
    private static final String PAYER = "pay-now-payer";

    @org.springframework.beans.factory.annotation.Autowired
    private BillingLedger ledger;

    @Test
    @Tag("#9214")
    void shouldKeepTheRunOffAnInvoiceWhileThePayerPaysItOnTheHostedPage() {
        String payerId = joinedWithFailedRenewal();
        Invoice renewal = invoicesFor(payerId).getLast();
        String pay = ApiRoutes.ME_BILLING + "/invoice/" + renewal.getId() + "/pay";

        assertThat(post(pay, "{}", accountToken(PAYER)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post(pay, "{}", accountToken(PAYER)).getStatusCode())
                .as("one hosted payment at a time")
                .isEqualTo(HttpStatus.CONFLICT);
        int charges = paymentProcessor.charges().size();
        runOn("2026-07-01");
        assertThat(paymentProcessor.charges())
                .as("no off-session charge while the page is open")
                .hasSize(charges);

        String hosted = paymentProcessor.hostedPayments().getLast().paymentId();
        forward("payment_intent.payment_failed", """
                {"id":"pi_hosted_try","object":"payment_intent","status":"requires_payment_method",
                 "last_payment_error":{"code":"card_declined"},
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s","hosted":"true"}}
                """.formatted(hosted));
        assertThat(mongoTemplate.findById(hosted, Payment.class).getStatus())
                .as("a declined try leaves the page open")
                .isEqualTo(Payment.PENDING);

        forward("checkout.session.expired", """
                {"id":"cs_test_expired","object":"checkout.session","status":"expired",
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s"}}
                """.formatted(hosted));

        assertThat(mongoTemplate.findById(hosted, Payment.class).getStatus()).isEqualTo(Payment.FAILED);
        Invoice back = invoicesFor(payerId).getLast();
        assertThat(back.getNextAttemptOn()).as("back on its retry schedule").isEqualTo("2026-07-01");
        assertThat(back.getAttempts())
                .as("an abandoned page is not a failed charge")
                .hasSize(1);
        runOn("2026-07-01");
        assertThat(paymentProcessor.charges()).hasSize(charges + 1);
    }

    @Test
    @Tag("#9214")
    void shouldPayTheInvoiceWhenTheHostedPaymentSucceeds() {
        String payerId = joinedWithFailedRenewal();
        Invoice renewal = invoicesFor(payerId).getLast();

        post(ApiRoutes.ME_BILLING + "/invoice/" + renewal.getId() + "/pay", "{}", accountToken(PAYER));
        confirm(paymentProcessor.hostedPayments().getLast().paymentId(), "pi_hosted_paid");

        assertThat(invoicesFor(payerId).getLast().getStatus()).isEqualTo(Invoice.PAID);
    }

    @Test
    @Tag("#9214")
    void shouldNotLetThePayerClaimAnInvoiceTheRunHasJustClaimed() {
        String payerId = joinedWithFailedRenewal();
        Invoice readByPayNow = invoicesFor(payerId).getLast();
        boolean[] payNowClaimed = {true};
        paymentProcessor.duringNextCharge(() -> payNowClaimed[0] = ledger.claimForHostedPayment(readByPayNow));

        runOn("2026-07-01");

        assertThat(payNowClaimed[0])
                .as("while the run's charge is with the processor, pay-now cannot claim the invoice too")
                .isFalse();
    }

    /** A signed-in payer who joined and paid, whose first renewal on 30 June was declined. */
    private String joinedWithFailedRenewal() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined =
                body(join(adultJoin(planId, "Roisin Daly", "roisin@example.test", null), accountToken(PAYER)));
        String payerId = joined.path("payerId").asString();
        saveMethod(payerId, "card");
        confirmLastCharge();
        paymentProcessor.chargesAnswer(ChargeResult.Outcome.FAILED);
        runOn("2026-06-30");
        assertThat(invoicesFor(payerId).getLast().getNextAttemptOn()).isEqualTo("2026-07-01");
        return payerId;
    }
}
