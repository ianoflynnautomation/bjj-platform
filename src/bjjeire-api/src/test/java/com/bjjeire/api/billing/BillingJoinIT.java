package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.PaymentProcessor.ChargeRequest;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.web.ProblemTypes;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * A member joins online with Billing on: plan, waiver, a saved payment method on the hosted page, then a charge each
 * period until they cancel. A charge is paid only once Stripe's event is fetched back by id ({@code #9211}).
 */
class BillingJoinIT extends BillingIntegrationTest {
    @Test
    @Tag("#9211")
    void shouldJoinOnlineAndBeChargedEachPeriodUntilCancelled() {
        billingOn();
        String planId = monthlyPlan(7900, 2500);

        ResponseEntity<String> joined = join(adultJoin(planId, "Aoife Byrne", "aoife@example.test", null), null);

        assertThat(joined.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode result = body(joined);
        String payerId = result.path("payerId").asString();
        String memberId = result.path("memberIds").get(0).asString();
        assertThat(result.path("setupUrl").asString()).startsWith("https://checkout.stripe.test/");
        Member member = mongoTemplate.findById(memberId, Member.class);
        assertThat(member.getState()).isEqualTo(Member.ACTIVE);
        assertThat(member.getWaiver().version()).isEqualTo("2026-1");
        assertThat(member.getPayerId()).isEqualTo(payerId);
        assertThat(membershipOf(memberId).path("billingMode").asString()).isEqualTo(Membership.PROCESSOR);
        assertThat(paymentProcessor.customers()).singleElement().satisfies(customer -> {
            assertThat(customer.email()).isEqualTo("aoife@example.test");
            assertThat(customer.route().stripeAccount()).isEqualTo(ACCOUNT);
        });
        assertThat(paymentProcessor.setups()).singleElement().satisfies(setup -> {
            assertThat(setup.methods()).containsExactly(Payment.CARD, Payment.WALLET);
            assertThat(setup.route().stripeAccount()).isEqualTo(ACCOUNT);
        });

        Invoice first = invoicesFor(payerId).getFirst();
        assertThat(first.getStatus()).isEqualTo(Invoice.OPEN);
        assertThat(first.getLines())
                .extracting(InvoiceLine::kind)
                .containsExactly(InvoiceLine.MEMBERSHIP, InvoiceLine.SIGN_UP_FEE);
        assertThat(first.getTotal()).isEqualTo(10400);
        assertThat(first.getCurrency()).isEqualTo("EUR");
        assertThat(paymentProcessor.charges()).as("no method saved yet").isEmpty();

        saveMethod(payerId, "card");

        ChargeRequest charge = paymentProcessor.charges().getFirst();
        assertThat(charge.amount()).isEqualTo(10400);
        assertThat(charge.invoiceId()).isEqualTo(first.getId());
        assertThat(charge.customerRef()).startsWith("cus_test_");
        assertThat(charge.methodRef()).startsWith("pm_");
        assertThat(charge.route().stripeAccount()).isEqualTo(ACCOUNT);
        assertThat(charge.route().applicationFeeCents()).isZero();
        assertThat(mongoTemplate.findById(first.getId(), Invoice.class).getStatus())
                .as("the charge's own answer confirms nothing")
                .isEqualTo(Invoice.OPEN);
        assertThat(mongoTemplate.findById(charge.paymentId(), Payment.class).getStatus())
                .isEqualTo(Payment.PENDING);

        String eventId = forward("payment_intent.succeeded", """
                {"id":"pi_join","object":"payment_intent","status":"succeeded",
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s"}}
                """.formatted(charge.paymentId()));

        assertThat(mongoTemplate.findById(first.getId(), Invoice.class).getStatus())
                .isEqualTo(Invoice.PAID);
        Payment paid = mongoTemplate.findById(charge.paymentId(), Payment.class);
        assertThat(paid.getStatus()).isEqualTo(Payment.SUCCEEDED);
        assertThat(paid.getProcessor()).isEqualTo(Payment.STRIPE);
        assertThat(paid.getMethod()).isEqualTo(Payment.CARD);
        assertThat(paid.getProcessorRef()).isEqualTo("pi_join");
        List<MailMessage> receipts = mailer.awaitSent(1);
        assertThat(receipts.getFirst().to()).isEqualTo("aoife@example.test");
        assertThat(receipts.getFirst().body()).contains("104.00");

        redeliver(eventId);
        assertThat(mongoTemplate.findAll(Payment.class))
                .filteredOn(payment -> Payment.SUCCEEDED.equals(payment.getStatus()))
                .hasSize(1);

        runOn("2026-06-30");

        assertThat(paymentProcessor.charges()).hasSize(2);
        Invoice second = invoicesFor(payerId).getLast();
        assertThat(second.getPeriodStart()).isEqualTo("2026-06-30");
        assertThat(second.getTotal())
                .as("no sign-up fee after the first period")
                .isEqualTo(7900);
        assertThat(paymentProcessor.charges().getLast().methodRef()).isEqualTo(charge.methodRef());
        confirmLastCharge();
        assertThat(mongoTemplate.findById(second.getId(), Invoice.class).getStatus())
                .isEqualTo(Invoice.PAID);

        String membershipId = membershipOf(memberId).path("id").asString();
        long version = membershipOf(memberId).path("version").asLong();
        assertThat(post(
                                ApiRoutes.MEMBERSHIP + "/admin/" + membershipId + "/cancel",
                                "{\"version\":%d}".formatted(version),
                                OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        runOn("2026-07-30");

        assertThat(invoicesFor(payerId)).as("nothing raised after cancelling").hasSize(2);
        assertThat(paymentProcessor.charges()).hasSize(2);
    }

    @Test
    @Tag("#9211")
    void shouldChargeTheSignUpFeeOnTheFirstInvoiceAfterATrial() {
        billingOn();
        ResponseEntity<String> plan =
                post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                {"name":"Monthly with a trial","kind":"recurring","locationIds":["%s"],
                 "prices":[{"locationId":"%s","amount":7900,"currency":"EUR"}],
                 "period":"month","signUpFee":2500,"trialDays":14,"anyOpenHours":true,"active":true}
                """.formatted(HERE, HERE), OWNER_TOKEN);
        String planId = body(plan).path("id").asString();
        JsonNode joined = body(join(adultJoin(planId, "Eimear Nolan", "eimear@example.test", null), null));
        String payerId = joined.path("payerId").asString();
        assertThat(invoicesFor(payerId)).as("nothing is due during the trial").isEmpty();
        saveMethod(payerId, "card");

        runOn("2026-06-14");

        Invoice first = invoicesFor(payerId).getFirst();
        assertThat(first.getLines())
                .extracting(InvoiceLine::kind)
                .containsExactly(InvoiceLine.MEMBERSHIP, InvoiceLine.SIGN_UP_FEE);
        assertThat(first.getTotal()).isEqualTo(10400);
        confirmLastCharge();
        runOn("2026-07-14");
        assertThat(invoicesFor(payerId).getLast().getTotal())
                .as("the fee is charged once")
                .isEqualTo(7900);
    }

    @Test
    @Tag("#9211")
    void shouldRefuseToJoinWithoutTheWaiver() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        String noWaiver = adultJoin(planId, "Ciara Doyle", "ciara@example.test", null)
                .replace("\"waiver\":{\"version\":\"2026-1\",\"signedBy\":\"Ciara Doyle\"},", "");

        ResponseEntity<String> refused = join(noWaiver, null);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(refused.getBody()).contains("WAIVER_REQUIRED");
        assertThat(mongoTemplate.findAll(Member.class)).isEmpty();
        assertThat(mongoTemplate.findAll(Payer.class)).isEmpty();
        assertThat(mongoTemplate.findAll(Invoice.class)).isEmpty();
        assertThat(paymentProcessor.customers()).isEmpty();
    }

    @Test
    @Tag("#9211")
    void shouldNotOfferOnlineJoiningWhereBillingIsOff() {
        assertThat(putFeature("Gym", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        String planId = monthlyPlan(7900, null);

        ResponseEntity<String> refused = join(adultJoin(planId, "Eoin Walsh", "eoin@example.test", null), null);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(mongoTemplate.findAll(Member.class)).isEmpty();
    }

    @Test
    @Tag("#9211")
    void shouldRefuseToJoinBeforeTheOrganisationHasAPaymentAccount() {
        billingOn();
        String planId = monthlyPlan(7900, null);
        com.bjjeire.api.testsupport.ConnectTestSupport.connectCentral(mongoTemplate, null);

        ResponseEntity<String> refused = join(adultJoin(planId, "Sean Ryan", "sean@example.test", null), null);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refused).path("type").asString()).isEqualTo(ProblemTypes.PAYMENT_ACCOUNT_MISSING.toString());
        assertThat(mongoTemplate.findAll(Member.class)).isEmpty();
    }
}
