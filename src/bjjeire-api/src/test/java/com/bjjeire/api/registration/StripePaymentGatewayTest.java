package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.registration.PaymentGateway.CheckoutRequest;
import com.bjjeire.api.registration.PaymentGateway.CheckoutStatus;
import com.bjjeire.api.registration.PaymentGateway.PaymentGatewayException;
import com.bjjeire.api.registration.PaymentGateway.RefundRequest;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.InvalidRequestException;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What a failed "retrieve Checkout Session" means for a sign-up. */
class StripePaymentGatewayTest {
    @Test
    void shouldTreatASessionStripeDoesNotKnowAsClosed() {
        // After a key or sandbox switch, or test to live, the old sessions are gone for good.
        InvalidRequestException missing =
                new InvalidRequestException("No such checkout.session", "id", "req_1", "resource_missing", 404, null);

        assertThat(StripePaymentGateway.statusWhenRetrieveFails(missing)).isEqualTo(CheckoutStatus.EXPIRED);
    }

    @Test
    void shouldReportAnyOtherFailureAsUnknown() {
        ApiConnectionException offline = new ApiConnectionException("connection refused");
        InvalidRequestException badKey =
                new InvalidRequestException("Invalid API key", null, "req_2", "api_key_invalid", 401, null);

        assertThatThrownBy(() -> StripePaymentGateway.statusWhenRetrieveFails(offline))
                .isInstanceOf(PaymentGatewayException.class);
        assertThatThrownBy(() -> StripePaymentGateway.statusWhenRetrieveFails(badKey))
                .isInstanceOf(PaymentGatewayException.class);
    }

    /** ADR-0016: both webhooks see every event, so each session says whose it is. */
    @Test
    @Tag("#6027")
    void shouldMarkEveryCheckoutSessionAsARegistration() {
        CheckoutRequest request = new CheckoutRequest(
                "reg1",
                "comp1",
                "div1",
                "Open — -76 kg",
                2500,
                "EUR",
                "a@example.test",
                Instant.parse("2026-05-31T00:32:00Z"),
                "https://bjjeire.test/ok",
                "https://bjjeire.test/cancel",
                "checkout-reg1-1",
                PaymentRoute.PLATFORM);

        assertThat(StripePaymentGateway.checkoutParams(request).getMetadata())
                .containsEntry("bjjeireKind", "registration")
                .containsEntry("registrationId", "reg1");
    }

    @Test
    @Tag("#6027")
    void shouldMarkEveryRefundAsARegistration() {
        RefundRequest request = new RefundRequest("reg1", "pi_1", 2500, "refund-reg1", PaymentRoute.PLATFORM);

        assertThat(StripePaymentGateway.refundParams(request).getMetadata())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("bjjeireKind", "registration")
                .containsEntry("registrationId", "reg1");
    }

    private static CheckoutRequest routed(PaymentRoute route) {
        return new CheckoutRequest(
                "reg1",
                "comp1",
                "div1",
                "Open — -76 kg",
                2500,
                "EUR",
                "a@example.test",
                Instant.parse("2026-05-31T00:32:00Z"),
                "https://bjjeire.test/ok",
                "https://bjjeire.test/cancel",
                "checkout-reg1-1",
                route);
    }

    /** ADR-0025: every session names the organisation and the hosting location. */
    @Test
    @Tag("#9121")
    void shouldNameTheOrganisationAndLocationOnTheSessionAndItsPayment() {
        var params = StripePaymentGateway.checkoutParams(routed(new PaymentRoute("acct_1", 0, "bjjeire", "loc1")));

        assertThat(params.getMetadata())
                .containsEntry("bjjeireKind", "registration")
                .containsEntry("orgSlug", "bjjeire")
                .containsEntry("locationId", "loc1");
        assertThat(params.getPaymentIntentData().getMetadata())
                .containsEntry("bjjeireKind", "registration")
                .containsEntry("registrationId", "reg1")
                .containsEntry("orgSlug", "bjjeire")
                .containsEntry("locationId", "loc1");
    }

    /** At 0% Stripe is sent no application fee at all; above it the fee is the whole-cent amount. */
    @Test
    @Tag("#9121")
    void shouldAskForAnApplicationFeeOnlyWhenThereIsOne() {
        assertThat(StripePaymentGateway.checkoutParams(routed(new PaymentRoute("acct_1", 0, "bjjeire", "loc1")))
                        .getPaymentIntentData()
                        .getApplicationFeeAmount())
                .isNull();
        assertThat(StripePaymentGateway.checkoutParams(routed(new PaymentRoute("acct_1", 125, "bjjeire", "loc1")))
                        .getPaymentIntentData()
                        .getApplicationFeeAmount())
                .isEqualTo(125L);
    }

    @Test
    @Tag("#9122")
    void shouldNameTheOrganisationAndLocationOnTheRefund() {
        var params = StripePaymentGateway.refundParams(new RefundRequest(
                "reg1", "pi_1", 2500, "refund-reg1", new PaymentRoute("acct_1", 0, "bjjeire", "loc1")));

        assertThat(params.getMetadata())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("bjjeireKind", "registration")
                .containsEntry("orgSlug", "bjjeire")
                .containsEntry("locationId", "loc1");
    }
}
