package com.bjjeire.api.organisation;

import com.bjjeire.api.common.PaymentRoute;

/**
 * Where a sale is paid (spec 007 FR-012, FR-015, ADR-0025). Registration and the shop ask before they open a Checkout
 * Session, and store the answer on the payment so a refund goes back the same way (FR-014, FR-017).
 */
public interface PaymentAccounts {
    /**
     * The route for a new sale at {@code locationId}: the central account, or the location's own in per-location mode,
     * with the platform fee on {@code amountCents}. In central mode before an account is connected the sale is taken on
     * the platform's own account, as before 007.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code payment-account-missing} in
     *     per-location mode when the location has no connected account (FR-015, #9123)
     */
    PaymentRoute routeFor(String locationId, int amountCents);

    /**
     * The route for refunding a payment taken on {@code stripeAccount}: always the account that received it, whatever
     * the mode is now (FR-014, FR-017). A null account is the platform's own.
     */
    PaymentRoute refundRoute(String stripeAccount, String locationId);
}
