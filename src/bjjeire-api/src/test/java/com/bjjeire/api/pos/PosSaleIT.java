package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.PaymentProcessor;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationLocation;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** A sale at the desk: totals with tax, cash, a card on a reader, and a declined card ({@code #9250}). */
class PosSaleIT extends PosIntegrationTest {
    private static final String THERE = "6650000000000000000000c9";

    @Test
    @Tag("#9250")
    void shouldTotalADropInAProductAndAnItemWithTaxAndRecordCashAtOnce() {
        posOn();
        String memberId = member("Aoife Byrne", "aoife@example.test");
        String dropIn = plan(MembershipPlan.DROP_IN, "Drop-in", 1500);
        String rashGuard = rashGuard(3000, 5);
        String water = item("Water", 200, 1350);

        JsonNode sale = sale(
                memberId,
                "[%s,%s,%s]".formatted(line("dropIn", dropIn, 1), productLine(rashGuard, 1), line("other", water, 2)));

        assertThat(sale.path("state").asString()).isEqualTo("open");
        assertThat(sale.path("currency").asString()).isEqualTo("EUR");
        assertThat(sale.path("total").asInt()).isEqualTo(4900);
        assertThat(sale.path("taxTotal").asInt()).isEqualTo(124 + 561 + 48);
        JsonNode lines = sale.path("lines");
        assertThat(lines.get(0).path("taxRate").asInt()).isEqualTo(900);
        assertThat(lines.get(0).path("taxAmount").asInt()).isEqualTo(124);
        assertThat(lines.get(1).path("taxRate").asInt()).isEqualTo(2300);
        assertThat(lines.get(2).path("amount").asInt()).isEqualTo(400);
        assertThat(lines.get(2).path("taxRate").asInt()).isEqualTo(1350);
        Invoice invoice = mongoTemplate.findById(sale.path("invoiceId").asString(), Invoice.class);
        assertThat(invoice.getStatus()).isEqualTo(Invoice.DRAFT);
        assertThat(invoice.getNextAttemptOn()).isNull();

        ResponseEntity<String> paid = cash(sale.path("id").asString());

        assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(paid).path("state").asString()).isEqualTo("completed");
        assertThat(body(paid).path("method").asString()).isEqualTo(Payment.CASH);
        Payment payment = mongoTemplate.findById(body(paid).path("paymentId").asString(), Payment.class);
        assertThat(payment.getStatus()).isEqualTo(Payment.SUCCEEDED);
        assertThat(payment.getProcessor()).isEqualTo(Payment.PROCESSOR_NONE);
        assertThat(payment.getAmount()).isEqualTo(4900);
        assertThat(mongoTemplate.findById(invoice.getId(), Invoice.class).getStatus())
                .isEqualTo(Invoice.PAID);
        assertThat(paymentProcessor.inPersonPayments()).isEmpty();
        awaitStock(rashGuard, 4);
    }

    @Test
    @Tag("#9250")
    void shouldCompleteACardSaleOnlyWhenTheReaderPaymentEventIsReadBack() {
        posOn();
        String rashGuard = rashGuard(3000, 5);
        String readerId = reader();
        JsonNode sale = sale(null, "[%s]".formatted(productLine(rashGuard, 1)));
        String saleId = sale.path("id").asString();

        ResponseEntity<String> sent = card(saleId, readerId);

        assertThat(sent.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(sent).path("state").asString()).isEqualTo("awaitingReader");
        List<PaymentProcessor.InPersonRequest> asked = paymentProcessor.inPersonPayments();
        assertThat(asked).hasSize(1);
        assertThat(asked.getFirst().readerRef()).isEqualTo(READER_REF);
        assertThat(asked.getFirst().amount()).isEqualTo(3000);
        assertThat(asked.getFirst().route().stripeAccount()).isEqualTo(ACCOUNT);
        String paymentId = body(sent).path("paymentId").asString();
        assertThat(mongoTemplate.findById(paymentId, Payment.class).getStatus()).isEqualTo(Payment.PENDING);
        // The reader's answer to the request is no confirmation; only the event read back by id is.
        assertThat(readSale(saleId).path("state").asString()).isEqualTo("awaitingReader");
        assertThat(cash(saleId).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        readerPaid(paymentId);

        JsonNode done = awaitSale(saleId, "completed");
        assertThat(done.path("method").asString()).isEqualTo(Payment.TERMINAL);
        assertThat(mongoTemplate.findById(paymentId, Payment.class).getStatus()).isEqualTo(Payment.SUCCEEDED);
        assertThat(mongoTemplate
                        .findById(sale.path("invoiceId").asString(), Invoice.class)
                        .getStatus())
                .isEqualTo(Invoice.PAID);
        awaitStock(rashGuard, 4);
    }

    @Test
    @Tag("#9250")
    void shouldKeepADeclinedSaleOpenToRetryOrTakeCashOrCancel() {
        posOn();
        String water = item("Water", 200, 0);
        String readerId = reader();
        String saleId =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        String firstPayment = body(card(saleId, readerId)).path("paymentId").asString();

        readerDeclined(firstPayment);

        JsonNode open = awaitSale(saleId, "open");
        assertThat(open.path("failureCode").asString()).isEqualTo("insufficient_funds");
        assertThat(mongoTemplate.findById(firstPayment, Payment.class).getStatus())
                .isEqualTo(Payment.FAILED);

        ResponseEntity<String> retried = card(saleId, readerId);
        assertThat(retried.getStatusCode()).isEqualTo(HttpStatus.OK);
        String secondPayment = body(retried).path("paymentId").asString();
        assertThat(secondPayment).isNotEqualTo(firstPayment);
        readerDeclined(secondPayment);
        awaitSale(saleId, "open");

        ResponseEntity<String> paid = cash(saleId);
        assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(paid).path("state").asString()).isEqualTo("completed");

        String other =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        ResponseEntity<String> cancelled = post(ADMIN + "/sale/" + other + "/cancel", "{}", FRONT_DESK_TOKEN);
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(cancelled).path("state").asString()).isEqualTo("cancelled");
        assertThat(mongoTemplate
                        .findById(body(cancelled).path("invoiceId").asString(), Invoice.class)
                        .getStatus())
                .isEqualTo(Invoice.VOID);
    }

    @Test
    @Tag("#9250")
    void shouldRefuseAPlanWithoutAMemberTooMuchStockAndAMemberOfAnotherLocation() {
        posOn();
        String dropIn = plan(MembershipPlan.DROP_IN, "Drop-in", 1500);
        String rashGuard = rashGuard(3000, 1);

        ResponseEntity<String> noMember =
                startSale(null, "[%s]".formatted(line("dropIn", dropIn, 1)), FRONT_DESK_TOKEN);
        assertThat(noMember.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(body(noMember).path("errors").get(0).path("errorCode").asString())
                .isEqualTo("MEMBER_REQUIRED");

        ResponseEntity<String> tooMany = startSale(null, "[%s]".formatted(productLine(rashGuard, 2)), FRONT_DESK_TOKEN);
        assertThat(tooMany.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(tooMany).path("type").asString()).isEqualTo("urn:bjjeire:out-of-stock");
        assertThat(heldOf(rashGuard)).isZero();

        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        String elsewhere = member("Siobhan Cork", "siobhan@example.test", "siobhan@example.test", THERE);
        ResponseEntity<String> notTheirs =
                startSale(elsewhere, "[%s]".formatted(line("dropIn", dropIn, 1)), FRONT_DESK_TOKEN);
        assertThat(notTheirs.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body(notTheirs).path("reason").asString()).isEqualTo("location");
    }

    @Test
    @Tag("#9250")
    void shouldCancelASaleWaitingOnTheReaderUnlessTheCardWasTaken() {
        posOn();
        String water = item("Water", 200, 2300);
        String readerId = reader();
        String first =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        assertThat(card(first, readerId).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> cancelled = post(ADMIN + "/sale/" + first + "/cancel", "{}", FRONT_DESK_TOKEN);

        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(cancelled).path("state").asString()).isEqualTo("cancelled");
        assertThat(mongoTemplate
                        .findById(body(cancelled).path("invoiceId").asString(), Invoice.class)
                        .getStatus())
                .isEqualTo(Invoice.VOID);

        String second =
                sale(null, "[%s]".formatted(line("other", water, 1))).path("id").asString();
        ResponseEntity<String> waiting = card(second, readerId);
        String paymentId = body(waiting).path("paymentId").asString();
        paymentProcessor.paidAtReader("pi_desk_" + paymentId);

        ResponseEntity<String> tooLate = post(ADMIN + "/sale/" + second + "/cancel", "{}", FRONT_DESK_TOKEN);

        assertThat(tooLate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(readSale(second).path("state").asString()).isEqualTo("awaitingReader");
        readerPaid(paymentId);
        assertThat(awaitSale(second, "completed").path("method").asString()).isEqualTo(Payment.TERMINAL);
    }

    @Test
    @Tag("#9250")
    void shouldAnswerNotFoundWhilePointOfSaleIsOffAndRefuseACoach() {
        posOn();
        String water = item("Water", 200, 0);
        ResponseEntity<String> coach = startSale(null, "[%s]".formatted(line("other", water, 1)), COACH_TOKEN);
        assertThat(coach.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(putFeature("PointOfSale", "off").getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<String> off = startSale(null, "[%s]".formatted(line("other", water, 1)), FRONT_DESK_TOKEN);
        assertThat(off.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
