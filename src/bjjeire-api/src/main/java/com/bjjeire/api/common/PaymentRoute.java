package com.bjjeire.api.common;

import com.stripe.net.RequestOptions;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where one payment or refund goes (spec 007 slice 6, ADR-0025): the organisation's connected Stripe account, the
 * platform fee taken on it, and the metadata that names the organisation and location. Registration and the shop both
 * use it.
 *
 * @param stripeAccount the connected account the charge is made on, or null for the platform's own account (a payment
 *     taken before the organisation connected one)
 * @param applicationFeeCents the platform fee, whole cents; 0 sends no {@code application_fee_amount}
 * @param orgSlug the organisation, as {@code metadata.orgSlug}; null to leave it out
 * @param locationId the selling location, as {@code metadata.locationId}; null to leave it out
 */
public record PaymentRoute(String stripeAccount, int applicationFeeCents, String orgSlug, String locationId) {
    /** The platform's own account, with no fee and no organisation metadata: how payments were taken before 007. */
    public static final PaymentRoute PLATFORM = new PaymentRoute(null, 0, null, null);

    /** The metadata keys ADR-0025 adds beside {@link StripeMetadata#KIND}. */
    public static final String ORG_SLUG = "orgSlug";

    public static final String LOCATION_ID = "locationId";

    public PaymentRoute {
        stripeAccount = stripeAccount == null || stripeAccount.isBlank() ? null : stripeAccount;
        applicationFeeCents = Math.max(0, applicationFeeCents);
    }

    /** {@code orgSlug} and {@code locationId}, each only when known. */
    public Map<String, String> metadata() {
        Map<String, String> metadata = new LinkedHashMap<>();
        if (orgSlug != null && !orgSlug.isBlank()) {
            metadata.put(ORG_SLUG, orgSlug);
        }
        if (locationId != null && !locationId.isBlank()) {
            metadata.put(LOCATION_ID, locationId);
        }
        return metadata;
    }

    /** Whether Stripe should take a platform fee on the charge. */
    public boolean takesFee() {
        return applicationFeeCents > 0;
    }

    /** The same route for a refund: refunds carry no fee of their own. */
    public PaymentRoute forRefund() {
        return new PaymentRoute(stripeAccount, 0, orgSlug, locationId);
    }

    /** Request options with the idempotency key, made on the connected account when there is one. */
    public RequestOptions requestOptions(String idempotencyKey) {
        RequestOptions.RequestOptionsBuilder builder = RequestOptions.builder();
        if (idempotencyKey != null) {
            builder.setIdempotencyKey(idempotencyKey);
        }
        if (stripeAccount != null) {
            builder.setStripeAccount(stripeAccount);
        }
        return builder.build();
    }

    /** Request options for a read on {@code stripeAccount}, or on the platform account when it is null. */
    public static RequestOptions onAccount(String stripeAccount) {
        return new PaymentRoute(stripeAccount, 0, null, null).requestOptions(null);
    }
}
