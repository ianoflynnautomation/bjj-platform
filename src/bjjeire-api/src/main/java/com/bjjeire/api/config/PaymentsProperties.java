package com.bjjeire.api.config;

import com.bjjeire.api.common.PlatformFee;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Payments on the organisation's own Stripe account (spec 007 slice 6, ADR-0025, research R10).
 *
 * @param feeBasisPoints the platform fee, one rule for every organisation (FR-011a); 0 until the operator sets a rate.
 *     Clamped to 0–10 000
 * @param connectWebhookSecret signing secret of the platform's Connect webhook endpoint,
 *     {@code /api/v1/stripe/connect-webhook}. Interim until the control plane (sub-record 008) receives Connect events;
 *     never logged
 * @param platformServiceToken the token the control plane sends on {@code /internal/v1/stripe-events}; blank refuses
 *     every call. Unused by callers until 008; never logged
 */
@ConfigurationProperties(prefix = "bjj-platform.payments")
public record PaymentsProperties(int feeBasisPoints, String connectWebhookSecret, String platformServiceToken) {
    public PaymentsProperties {
        feeBasisPoints = Math.clamp(feeBasisPoints, 0, PlatformFee.MAX_BASIS_POINTS);
        connectWebhookSecret = connectWebhookSecret == null ? "" : connectWebhookSecret.trim();
        platformServiceToken = platformServiceToken == null ? "" : platformServiceToken.trim();
    }

    @Override
    public String toString() {
        return "PaymentsProperties[feeBasisPoints=" + feeBasisPoints + ", connectWebhookSecret="
                + (connectWebhookSecret.isEmpty() ? "" : "***") + ", platformServiceToken="
                + (platformServiceToken.isEmpty() ? "" : "***") + "]";
    }
}
