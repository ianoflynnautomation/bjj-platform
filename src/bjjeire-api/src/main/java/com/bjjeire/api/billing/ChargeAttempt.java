package com.bjjeire.api.billing;

import java.time.Instant;

/**
 * One try at charging an invoice.
 *
 * @param outcome {@code pending} (the processor is working on it), {@code failed}, or {@code actionRequired} (the payer
 *     must authenticate; counts as failed for the retry schedule)
 * @param failureCode the processor's reason, when it gave one
 */
public record ChargeAttempt(Instant at, String paymentId, String outcome, String failureCode) {
    public static final String PENDING = "pending";
    public static final String FAILED = "failed";
    public static final String ACTION_REQUIRED = "actionRequired";
}
