package com.bjjeire.api.order;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An order's Stripe Checkout and what became of it. Holds no card details (FR-010). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderPayment {
    private String checkoutSessionId;
    private String checkoutUrl;
    private String paymentIntentId;

    /**
     * The connected Stripe account the payment was taken on (spec 007 slice 6). Null means the platform's own account,
     * for a payment taken before the organisation connected one. Its refund and status lookups go to the same account,
     * whatever the payment mode is later (FR-014, FR-017).
     */
    private String stripeAccount;

    /** The platform fee taken on the payment, in whole cents; 0 while the rate is 0% (FR-011a). */
    private int applicationFeeCents;

    @Builder.Default
    private OrderPaymentStatus status = OrderPaymentStatus.PENDING;

    private Instant paidAt;

    /** Set once when the hold sweep found the session paid with no webhook, and raised it for the organiser. */
    private Instant unconfirmedAlertedAt;
}
