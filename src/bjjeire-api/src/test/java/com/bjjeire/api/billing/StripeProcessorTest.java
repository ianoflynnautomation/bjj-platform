package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.PaymentProcessor.ChargeRequest;
import com.bjjeire.api.billing.PaymentProcessor.HostedPaymentRequest;
import com.bjjeire.api.billing.PaymentProcessor.SetupRequest;
import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.StripeMetadata;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * What the adapter asks Stripe for (ADR-0025, ADR-0033): direct charges on the connected account with the platform fee
 * on each charge, off-session for the billing run, and every object marked as gym billing so its events come back here.
 */
@Tag("#9211")
class StripeProcessorTest {
    private static final PaymentRoute ROUTE = new PaymentRoute("acct_gym", 158, "bjjeire", "loc1");

    @Test
    void shouldChargeOffSessionOnTheConnectedAccountWithTheFee() {
        var params = StripeProcessor.offSessionParams(
                new ChargeRequest("pay1", "inv1", 7900, "EUR", "cus_1", "pm_1", Payment.CARD, ROUTE, "June"));

        assertThat(params.getAmount()).isEqualTo(7900L);
        assertThat(params.getCurrency()).isEqualTo("eur");
        assertThat(params.getCustomer()).isEqualTo("cus_1");
        assertThat(params.getPaymentMethod()).isEqualTo("pm_1");
        assertThat(params.getConfirm()).isTrue();
        assertThat(params.getApplicationFeeAmount()).isEqualTo(158L);
        assertThat(params.getMetadata())
                .containsEntry(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .containsEntry("paymentId", "pay1")
                .containsEntry("invoiceId", "inv1")
                .containsEntry("orgSlug", "bjjeire")
                .containsEntry("locationId", "loc1");
        assertThat(ROUTE.requestOptions("pay1").getStripeAccount()).isEqualTo("acct_gym");
    }

    @Test
    @Tag("#9250")
    void shouldAskForACardPresentPaymentOnTheConnectedAccountForADeskReader() {
        var params = StripeProcessor.inPersonParams(new PaymentProcessor.InPersonRequest(
                "pay9", "inv9", 4900, "EUR", "tmr_desk", ROUTE, "Front desk sale"));

        assertThat(params.getAmount()).isEqualTo(4900L);
        assertThat(params.getCurrency()).isEqualTo("eur");
        assertThat(params.getAllowedPaymentMethodTypes())
                .extracting(type -> type.getValue())
                .containsExactly("card_present");
        assertThat(params.getApplicationFeeAmount()).isEqualTo(158L);
        assertThat(params.getMetadata())
                .containsEntry(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .containsEntry("paymentId", "pay9")
                .containsEntry("invoiceId", "inv9");
    }

    @Test
    void shouldSendNoFeeWhenTheRateIsZero() {
        var params = StripeProcessor.offSessionParams(new ChargeRequest(
                "pay1",
                "inv1",
                7900,
                "EUR",
                "cus_1",
                "pm_1",
                Payment.SEPA_DEBIT,
                new PaymentRoute("acct_gym", 0, null, null),
                "June"));

        assertThat(params.getApplicationFeeAmount()).isNull();
        assertThat(params.getAllowedPaymentMethodTypes())
                .extracting(type -> type.getValue())
                .containsExactly("sepa_debit");
    }

    @Test
    void shouldSaveOnlyTheLocationsMethodsInHostedSetup() {
        var params = StripeProcessor.setupParams(new SetupRequest(
                "p1",
                "cus_1",
                "EUR",
                List.of(Payment.CARD, Payment.WALLET, Payment.SEPA_DEBIT),
                ROUTE,
                "https://gym.test/join/complete",
                "https://gym.test/join"));

        assertThat(params.getMode().getValue()).isEqualTo("setup");
        assertThat(params.getCustomer()).isEqualTo("cus_1");
        assertThat(params.getAllowedPaymentMethodTypes())
                .extracting(type -> type.getValue())
                .containsExactly("card", "sepa_debit");
        assertThat(params.getSetupIntentData().getMetadata())
                .containsEntry(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .containsEntry("payerId", "p1");
        assertThat(params.getSuccessUrl()).isEqualTo("https://gym.test/join/complete");
    }

    @Test
    void shouldPayAnInvoiceOnTheHostedPageWithTheFee() {
        var params = StripeProcessor.hostedPaymentParams(new HostedPaymentRequest(
                "pay2", "inv1", 4500, "EUR", "cus_1", ROUTE, "June", "https://gym.test/m/billing"));

        assertThat(params.getMode().getValue()).isEqualTo("payment");
        assertThat(params.getPaymentIntentData().getApplicationFeeAmount()).isEqualTo(158L);
        assertThat(params.getAllowedPaymentMethodTypes())
                .as("a delayed debit on the page could fail after it closes")
                .extracting(type -> type.getValue())
                .containsExactly("card");
        assertThat(params.getPaymentIntentData().getMetadata())
                .containsEntry("hosted", "true")
                .containsEntry(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .containsEntry("paymentId", "pay2");
        assertThat(params.getLineItems().getFirst().getPriceData().getUnitAmount())
                .isEqualTo(4500L);
    }
}
