package com.bjjeire.api.registration;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What was charged for a sign-up. Holds no card data (FR-023). Embedded in {@link CompetitionRegistration}. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {
    private String checkoutSessionId;

    /** The hosted Checkout page; returned again while the hold lasts, so one sign-up has one payable session. */
    private String checkoutUrl;

    private String paymentIntentId;

    /** The competition's fee when the sign-up started; a later fee change never touches it. */
    private int amountCents;

    private String currency;
    private PaymentStatus status;

    /**
     * The connected Stripe account the payment was taken on (spec 007 slice 6). Null means the platform's own account,
     * for a payment taken before the organisation connected one. Its refund and status lookups go to the same account,
     * whatever the payment mode is later (FR-014, FR-017).
     */
    private String stripeAccount;

    /** The platform fee taken on the payment, in whole cents; 0 while the rate is 0% (FR-011a). */
    private int applicationFeeCents;

    private Instant paidAt;

    /**
     * When the hold sweep found this session paid at Stripe but no webhook had confirmed it, and raised the alert. Set
     * once, so the alert fires once; the place stays held until the webhook arrives.
     */
    private Instant unconfirmedAlertedAt;
}
