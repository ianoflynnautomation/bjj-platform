package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.PaymentProcessor.ChargeResult;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * An owner opens a member's billing: every invoice, payment, refund, discount and failed attempt. Reading it needs
 * {@code MONEY_FIGURES}; refunding needs {@code REFUND} ({@code #9215}).
 */
class BillingHistoryIT extends BillingIntegrationTest {
    @Test
    @Tag("#9215")
    void shouldShowEveryInvoicePaymentRefundDiscountAndFailedAttemptAndRefundUnderTheRole() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        String discountId = body(post(BILLING_ADMIN + "/discount", """
                        {"name":"Loyalty","kind":"amount","value":900,"active":true}
                        """, OWNER_TOKEN))
                .path("id")
                .asString();
        JsonNode joined = joinedAndPaid(planId, "Maeve Dunne", "maeve@example.test");
        String memberId = joined.path("memberIds").get(0).asString();
        String membershipId = joined.path("membershipIds").get(0).asString();
        post(
                BILLING_ADMIN + "/membership/" + membershipId + "/discount",
                "{\"discountId\":\"%s\"}".formatted(discountId),
                OWNER_TOKEN);
        paymentProcessor.scriptCharge(ChargeResult.Outcome.FAILED, "expired_card");
        runOn("2026-06-30");
        runOn("2026-07-01");
        confirmLastCharge();

        JsonNode history = history(memberId);

        assertThat(history.path("invoices")).hasSize(2);
        JsonNode renewal = history.path("invoices").get(1);
        assertThat(renewal.path("status").asString()).isEqualTo(Invoice.PAID);
        assertThat(renewal.path("total").asInt()).isEqualTo(7000);
        assertThat(renewal.path("discounts").get(0).path("name").asString()).isEqualTo("Loyalty");
        assertThat(renewal.path("attempts")).hasSize(2);
        assertThat(renewal.path("attempts").get(0).path("failureCode").asString())
                .isEqualTo("expired_card");
        assertThat(renewal.path("attempts").get(0).path("outcome").asString()).isEqualTo(ChargeAttempt.FAILED);
        assertThat(renewal.path("attempts").get(1).path("outcome").asString())
                .as("the charge that paid the invoice is no longer processing")
                .isEqualTo(ChargeAttempt.SUCCEEDED);
        assertThat(history.path("payments")).hasSize(3);
        assertThat(history.path("payments").findValuesAsString("status"))
                .containsExactlyInAnyOrder(Payment.SUCCEEDED, Payment.FAILED, Payment.SUCCEEDED);
        assertThat(history.path("refunds")).isEmpty();

        assertThat(get(BILLING_ADMIN + "/member/" + memberId, COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get(BILLING_ADMIN + "/member/" + memberId, FRONT_DESK_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        String paidId = history.path("payments").get(0).path("id").asString();
        String refund = "{\"amount\":1000,\"reason\":\"Missed a week\"}";
        assertThat(post(BILLING_ADMIN + "/payment/" + paidId + "/refund", refund, FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post(BILLING_ADMIN + "/payment/" + paidId + "/refund", refund, COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<String> refunded = post(BILLING_ADMIN + "/payment/" + paidId + "/refund", refund, MANAGER_TOKEN);

        assertThat(refunded.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(refunded).path("status").asString())
                .as("settled only when the processor reports it")
                .isEqualTo(Refund.PENDING);
        assertThat(history(memberId).path("invoices").get(0).path("status").asString())
                .isEqualTo(Invoice.PAID);
        assertThat(paymentProcessor.refunds()).singleElement().satisfies(sent -> {
            assertThat(sent.amount()).isEqualTo(1000);
            assertThat(sent.paymentRef()).startsWith("pi_confirmed_");
            assertThat(sent.route().stripeAccount()).isEqualTo(ACCOUNT);
        });
        forward("refund.created", """
                {"id":"re_settled_1","object":"refund","status":"succeeded",
                 "metadata":{"bjjeireKind":"gymBilling","refundId":"%s"}}
                """.formatted(body(refunded).path("id").asString()));
        JsonNode after = history(memberId);
        assertThat(after.path("refunds")).singleElement().satisfies(row -> {
            assertThat(row.path("status").asString()).isEqualTo(Refund.SUCCEEDED);
            assertThat(row.path("amount").asInt()).isEqualTo(1000);
            assertThat(row.path("reason").asString()).isEqualTo("Missed a week");
        });
        assertThat(after.path("invoices").get(0).path("status").asString()).isEqualTo(Invoice.PARTIALLY_REFUNDED);
        assertThat(after.path("invoices")
                        .get(0)
                        .path("attempts")
                        .get(0)
                        .path("outcome")
                        .asString())
                .isEqualTo(ChargeAttempt.SUCCEEDED);

        ResponseEntity<String> tooMuch = post(
                BILLING_ADMIN + "/payment/" + paidId + "/refund", "{\"amount\":7000,\"reason\":\"x\"}", OWNER_TOKEN);
        assertThat(tooMuch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tooMuch.getBody()).contains("REFUND_TOO_LARGE");
        assertThat(paymentProcessor.refunds()).hasSize(1);
    }

    @Test
    @Tag("#9215")
    void shouldNeverRefundMoreThanThePaymentWhenRefundsArriveAtOnce() throws Exception {
        billingOn();
        String planId = monthlyPlan(7900, null);
        JsonNode joined = joinedAndPaid(planId, "Ciara Walsh", "ciara@example.test");
        String memberId = joined.path("memberIds").get(0).asString();
        String paidId = history(memberId).path("payments").get(0).path("id").asString();
        String path = BILLING_ADMIN + "/payment/" + paidId + "/refund";
        CountDownLatch start = new CountDownLatch(1);

        List<CompletableFuture<HttpStatusCode>> both = java.util.stream.IntStream.rangeClosed(1, 8)
                .boxed()
                .map(each -> CompletableFuture.supplyAsync(() -> {
                    try {
                        start.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                    return post(path, "{\"amount\":6000}", OWNER_TOKEN).getStatusCode();
                }))
                .toList();
        start.countDown();

        List<HttpStatusCode> answers = new ArrayList<>();
        for (CompletableFuture<HttpStatusCode> answer : both) {
            answers.add(answer.get(30, TimeUnit.SECONDS));
        }
        assertThat(answers).filteredOn(HttpStatus.CREATED::equals).hasSize(1);
        assertThat(answers).filteredOn(HttpStatus.BAD_REQUEST::equals).hasSize(7);
        assertThat(paymentProcessor.refunds()).hasSize(1);
    }
}
