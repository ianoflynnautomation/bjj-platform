package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.PaymentProcessor.ChargeResult;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.membership.Membership;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * The daily billing run with a fixed clock: due invoices are raised once however many copies run, saved methods are
 * charged off-session, failures retry on days 1, 3, 5 and 7, then the membership is past due and the payer and the
 * owner are told. A charge that needs the payer to authenticate sends them a link and counts as a failed attempt
 * ({@code #9214}).
 */
class BillingRunIT extends BillingIntegrationTest {
    @Test
    @Tag("#9214")
    void shouldRaiseOnceRetryOnScheduleThenMarkPastDueAndTellPayerAndOwner() throws Exception {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined = joinedAndPaid(planId, "Niall Brennan", "niall@example.test");
        String payerId = joined.path("payerId").asString();
        String memberId = joined.path("memberIds").get(0).asString();
        mailer.awaitSent(1);
        mailer.reset();
        paymentProcessor.chargesAnswer(ChargeResult.Outcome.FAILED);

        CountDownLatch start = new CountDownLatch(1);
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> awaitThenRun(start, "2026-06-30"));
        CompletableFuture<Void> second = CompletableFuture.runAsync(() -> awaitThenRun(start, "2026-06-30"));
        start.countDown();
        CompletableFuture.allOf(first, second).get();

        assertThat(invoicesFor(payerId))
                .as("one invoice for the period across two copies")
                .hasSize(2);
        assertThat(paymentProcessor.charges())
                .as("the join charge and one renewal")
                .hasSize(2);
        Invoice renewal = invoicesFor(payerId).getLast();
        assertThat(renewal.getAttempts()).singleElement().satisfies(attempt -> {
            assertThat(attempt.outcome()).isEqualTo(ChargeAttempt.FAILED);
            assertThat(attempt.failureCode()).isEqualTo("card_declined");
        });
        assertThat(renewal.getNextAttemptOn()).isEqualTo(LocalDate.parse("2026-07-01"));

        runOn("2026-06-30");
        assertThat(paymentProcessor.charges()).as("not again on the same day").hasSize(2);

        for (String day : List.of("2026-07-01", "2026-07-03", "2026-07-05")) {
            runOn(day);
            assertThat(mongoTemplate.findById(renewal.getId(), Invoice.class).getStatus())
                    .isEqualTo(Invoice.OPEN);
        }
        runOn("2026-07-07");

        Invoice pastDue = mongoTemplate.findById(renewal.getId(), Invoice.class);
        assertThat(pastDue.getAttempts()).hasSize(5);
        assertThat(pastDue.getStatus()).isEqualTo(Invoice.PAST_DUE);
        assertThat(pastDue.getNextAttemptOn()).isNull();
        Membership membership =
                mongoTemplate.findById(joined.path("membershipIds").get(0).asString(), Membership.class);
        assertThat(membership.getState()).isEqualTo(Membership.PAST_DUE);
        assertThat(membership.getPastDueSince()).isEqualTo(LocalDate.parse("2026-06-30"));
        assertThat(mongoTemplate.findAll(Payment.class))
                .filteredOn(payment -> Payment.FAILED.equals(payment.getStatus()))
                .hasSize(5);

        List<MailMessage> told = mailer.awaitSent(2);
        assertThat(told).extracting(MailMessage::to).contains("niall@example.test", "owner@example.test");

        runOn("2026-07-08");
        assertThat(paymentProcessor.charges()).as("no retry after past due").hasSize(6);
        assertThat(history(memberId).path("invoices").get(1).path("status").asString())
                .isEqualTo(Invoice.PAST_DUE);

        // A new card pays the past-due invoice, and the membership is active again.
        paymentProcessor.chargesAnswer(ChargeResult.Outcome.PROCESSING);
        saveMethod(joined.path("payerId").asString(), "card");
        confirmLastCharge();
        assertThat(mongoTemplate.findById(renewal.getId(), Invoice.class).getStatus())
                .isEqualTo(Invoice.PAID);
        Membership reinstated =
                mongoTemplate.findById(joined.path("membershipIds").get(0).asString(), Membership.class);
        assertThat(reinstated.getState()).isEqualTo(Membership.ACTIVE);
        assertThat(reinstated.getPastDueSince()).isNull();
    }

    @Test
    @Tag("#9214")
    void shouldSendAConfirmationLinkWhenTheBankAsksThePayerToAuthenticate() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined = joinedAndPaid(planId, "Orla Fitz", "orla@example.test");
        mailer.awaitSent(1);
        mailer.reset();
        paymentProcessor.scriptCharge(ChargeResult.Outcome.ACTION_REQUIRED, "authentication_required");

        runOn("2026-06-30");

        Invoice renewal = invoicesFor(joined.path("payerId").asString()).getLast();
        assertThat(renewal.getAttempts())
                .singleElement()
                .satisfies(attempt -> assertThat(attempt.outcome()).isEqualTo(ChargeAttempt.ACTION_REQUIRED));
        assertThat(renewal.getNextAttemptOn()).as("counts as a failed attempt").isEqualTo("2026-07-01");
        MailMessage link = mailer.awaitSent(1).getFirst();
        assertThat(link.to()).isEqualTo("orla@example.test");
        assertThat(link.body()).contains("/m/billing");
    }

    @Test
    @Tag("#9214")
    void shouldLetAnInvoiceWaitWithoutAttemptsUntilThePayerSavesAMethod() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined = body(join(adultJoin(planId, "Donal Kerr", "donal@example.test", null), null));
        String payerId = joined.path("payerId").asString();

        for (String day : List.of("2026-06-30", "2026-07-01", "2026-07-03", "2026-07-05", "2026-07-07")) {
            runOn(day);
        }

        assertThat(paymentProcessor.charges())
                .as("nothing to charge without a method")
                .isEmpty();
        assertThat(invoicesFor(payerId)).hasSize(2).allSatisfy(invoice -> {
            assertThat(invoice.getStatus()).isEqualTo(Invoice.OPEN);
            assertThat(invoice.getAttempts()).as("not a failed charge").isEmpty();
            assertThat(invoice.getNextAttemptOn()).isNull();
        });
        assertThat(membershipOf(joined.path("memberIds").get(0).asString())
                        .path("state")
                        .asString())
                .isNotEqualTo(Membership.PAST_DUE);

        saveMethod(payerId, "card");

        assertThat(paymentProcessor.charges())
                .as("both open invoices, once the method is saved")
                .hasSize(2);
    }

    @Test
    @Tag("#9214")
    void shouldRaiseNothingWhereBillingIsSwitchedOff() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined = joinedAndPaid(planId, "Tadhg Lynch", "tadhg@example.test");
        assertThat(putFeatureConfirmed("Billing").getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.OK);

        runOn("2026-06-30");

        assertThat(invoicesFor(joined.path("payerId").asString())).hasSize(1);
    }

    private org.springframework.http.ResponseEntity<String> putFeatureConfirmed(String feature) {
        return put(
                com.bjjeire.api.common.ApiRoutes.FEATURE_ADMIN + "/" + feature,
                "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}".formatted(featureVersion(feature)),
                OWNER_TOKEN);
    }

    private void awaitThenRun(CountDownLatch start, String day) {
        try {
            start.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        }
        runOn(day);
    }
}
