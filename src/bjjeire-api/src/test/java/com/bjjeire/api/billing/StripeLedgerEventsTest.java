package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.LedgerEvent.Kind;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stripe events, as Stripe serves them when re-read by id, become processor-neutral ledger events. Only objects marked
 * as gym billing are read; a shop or sign-up object is left to its own handler (ADR-0016, ADR-0033).
 */
@Tag("#9211")
class StripeLedgerEventsTest {
    private static final java.util.function.Function<String, String> NO_LOOKUP = methodRef -> null;

    @Test
    @Tag("#9214")
    void shouldLeaveAHostedPaymentOpenAfterADeclinedTryAndAbandonItWhenThePageExpires() {
        assertThat(StripeLedgerEvents.interpret(event("payment_intent.payment_failed", """
                {"id":"pi_3","object":"payment_intent","last_payment_error":{"code":"card_declined"},
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"pay3","hosted":"true"}}
                """), NO_LOOKUP))
                .isEmpty();

        LedgerEvent expired = StripeLedgerEvents.interpret(event("checkout.session.expired", """
                {"id":"cs_1","object":"checkout.session","metadata":{"bjjeireKind":"gymBilling","paymentId":"pay3"}}
                """), NO_LOOKUP)
                .orElseThrow();
        assertThat(expired.kind()).isEqualTo(Kind.PAYMENT_ABANDONED);
        assertThat(expired.paymentId()).isEqualTo("pay3");

        assertThat(StripeLedgerEvents.interpret(event("checkout.session.expired", """
                {"id":"cs_2","object":"checkout.session","metadata":{"bjjeireKind":"gymBilling","payerId":"p1"}}
                """), NO_LOOKUP))
                .as("an expired setup page changes nothing")
                .isEmpty();
    }

    @Test
    void shouldNameAWalletCardAsAWallet() {
        assertThat(StripeLedgerEvents.method("card", true)).isEqualTo(Payment.WALLET);
        assertThat(StripeLedgerEvents.method("card", false)).isEqualTo(Payment.CARD);
        assertThat(StripeLedgerEvents.method("sepa_debit", false)).isEqualTo(Payment.SEPA_DEBIT);
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void shouldReadASavedPaymentMethodFromASucceededSetupIntent() {
        // A setup-mode Checkout lists every type it offered; the saved method's own type is looked up.
        LedgerEvent event = StripeLedgerEvents.interpret(
                        event("setup_intent.succeeded", """
                {"id":"seti_1","object":"setup_intent","customer":"cus_9","payment_method":"pm_4",
                 "payment_method_types":["card","sepa_debit"],
                 "metadata":{"bjjeireKind":"gymBilling","payerId":"p1"}}
                """),
                        methodRef -> "pm_4".equals(methodRef) ? Payment.SEPA_DEBIT : null)
                .orElseThrow();

        assertThat(event.kind()).isEqualTo(Kind.METHOD_SAVED);
        assertThat(event.processor()).isEqualTo(Payment.STRIPE);
        assertThat(event.payerId()).isEqualTo("p1");
        assertThat(event.customerRef()).isEqualTo("cus_9");
        assertThat(event.methodRef()).isEqualTo("pm_4");
        assertThat(event.method()).isEqualTo(Payment.SEPA_DEBIT);
    }

    @Test
    void shouldReadTheMethodKinds() {
        assertThat(StripeLedgerEvents.method("card")).isEqualTo(Payment.CARD);
        assertThat(StripeLedgerEvents.method("bacs_debit")).isEqualTo(Payment.BACS_DEBIT);
        assertThat(StripeLedgerEvents.method("us_bank_account")).isEqualTo(Payment.ACH_DEBIT);
        assertThat(StripeLedgerEvents.method("card_present")).isEqualTo(Payment.TERMINAL);
        assertThat(StripeLedgerEvents.method("klarna")).isEqualTo(Payment.OTHER);
        assertThat(StripeLedgerEvents.processorMethod(Payment.WALLET)).isEqualTo("card");
        assertThat(StripeLedgerEvents.processorMethod(Payment.ACH_DEBIT)).isEqualTo("us_bank_account");
    }

    @Test
    void shouldReadASucceededAndAFailedPayment() {
        LedgerEvent paid = StripeLedgerEvents.interpret(event("payment_intent.succeeded", """
                {"id":"pi_1","object":"payment_intent","status":"succeeded",
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"pay1","invoiceId":"inv1"}}
                """), NO_LOOKUP)
                .orElseThrow();
        assertThat(paid.kind()).isEqualTo(Kind.PAYMENT_SUCCEEDED);
        assertThat(paid.paymentId()).isEqualTo("pay1");
        assertThat(paid.processorRef()).isEqualTo("pi_1");

        LedgerEvent failed = StripeLedgerEvents.interpret(event("payment_intent.payment_failed", """
                {"id":"pi_2","object":"payment_intent","status":"requires_payment_method",
                 "last_payment_error":{"code":"card_declined","decline_code":"insufficient_funds"},
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"pay2"}}
                """), NO_LOOKUP)
                .orElseThrow();
        assertThat(failed.kind()).isEqualTo(Kind.PAYMENT_FAILED);
        assertThat(failed.failureCode()).isEqualTo("insufficient_funds");
    }

    @Test
    void shouldReadARefundOnlyOnceItSettles() {
        LedgerEvent refunded = StripeLedgerEvents.interpret(event("refund.updated", """
                {"id":"re_1","object":"refund","status":"succeeded",
                 "metadata":{"bjjeireKind":"gymBilling","refundId":"r1"}}
                """), NO_LOOKUP)
                .orElseThrow();
        assertThat(refunded.kind()).isEqualTo(Kind.REFUND_SUCCEEDED);
        assertThat(refunded.refundId()).isEqualTo("r1");

        assertThat(StripeLedgerEvents.interpret(event("refund.updated", """
                {"id":"re_2","object":"refund","status":"failed",
                 "metadata":{"bjjeireKind":"gymBilling","refundId":"r2"}}
                """), NO_LOOKUP)
                        .orElseThrow()
                        .kind())
                .isEqualTo(Kind.REFUND_FAILED);
        assertThat(StripeLedgerEvents.interpret(event("refund.created", """
                {"id":"re_3","object":"refund","status":"pending",
                 "metadata":{"bjjeireKind":"gymBilling","refundId":"r3"}}
                """), NO_LOOKUP))
                .isEmpty();
    }

    @Test
    void shouldLeaveAnotherFeaturesObjectsAlone() {
        assertThat(StripeLedgerEvents.interpret(event("payment_intent.succeeded", """
                {"id":"pi_9","object":"payment_intent","metadata":{"bjjeireKind":"order","orderId":"o1"}}
                """), NO_LOOKUP))
                .isEmpty();
        assertThat(StripeLedgerEvents.interpret(event("payment_intent.succeeded", """
                {"id":"pi_8","object":"payment_intent","metadata":{}}
                """), NO_LOOKUP))
                .isEmpty();
        assertThat(StripeLedgerEvents.interpret(event("customer.created", """
                {"id":"cus_1","object":"customer","metadata":{"bjjeireKind":"gymBilling"}}
                """), NO_LOOKUP))
                .isEmpty();
    }

    private static JsonNode event(String type, String object) {
        return JSON.readTree("""
                {"id":"evt_1","type":"%s","account":"acct_gym","data":{"object":%s}}
                """.formatted(type, object));
    }
}
