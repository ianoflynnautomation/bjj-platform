package com.bjjeire.api.billing;

import java.time.Instant;

/**
 * One try at charging an invoice.
 *
 * @param outcome {@code pending} (the processor is working on it), {@code failed}, {@code actionRequired} (the payer
 *     must authenticate; counts as failed for the retry schedule), or {@code succeeded}, which is never stored: a
 *     pending attempt reads as succeeded once its invoice is paid
 * @param failureCode the processor's reason, when it gave one
 */
public record ChargeAttempt(Instant at, String paymentId, String outcome, String failureCode) {
    public static final String PENDING = "pending";
    public static final String FAILED = "failed";
    public static final String SUCCEEDED = "succeeded";
    public static final String ACTION_REQUIRED = "actionRequired";
}
