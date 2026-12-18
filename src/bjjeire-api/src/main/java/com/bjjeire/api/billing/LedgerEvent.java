package com.bjjeire.api.billing;

/**
 * What a processor event means to the ledger, whichever processor sent it (ADR-0033). Built only from an event the
 * processor served when asked by id.
 *
 * @param processor the processor's ledger name, {@code stripe}
 * @param payerId for {@link Kind#METHOD_SAVED}
 * @param paymentId our payment, for a payment event
 * @param refundId our refund, for a refund event
 * @param processorRef the processor's id for the object
 * @param customerRef the processor's customer, for {@link Kind#METHOD_SAVED}
 * @param methodRef the saved method, for {@link Kind#METHOD_SAVED}
 * @param method our method name ({@link Payment#CARD} …)
 * @param failureCode the processor's reason, for a failure
 */
public record LedgerEvent(
        Kind kind,
        String processor,
        String payerId,
        String paymentId,
        String refundId,
        String processorRef,
        String customerRef,
        String methodRef,
        String method,
        String failureCode) {
    /** The ledger changes a processor can report. */
    public enum Kind {
        METHOD_SAVED,
        PAYMENT_SUCCEEDED,
        PAYMENT_FAILED,
        /** The payer left a hosted payment page unpaid until it expired. Not a failed charge. */
        PAYMENT_ABANDONED,
        REFUND_SUCCEEDED,
        REFUND_FAILED
    }
}
