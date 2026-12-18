package com.bjjeire.api.billing;

import com.bjjeire.api.common.PaymentRoute;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The port every payment processor sits behind (ADR-0033, FR-018). Gym features read and write money only through
 * {@code billing}, and {@code billing} reaches a processor only through this interface. {@link StripeProcessor} is the
 * only adapter; a second processor is a second adapter. The desk's card readers ({@code startInPersonPayment}) come
 * with point of sale (slice S9).
 *
 * <p>Nothing an adapter returns confirms a payment. Only {@link #interpret} of an event the processor served when asked
 * by id does (ADR-0013, ADR-0025).
 */
public interface PaymentProcessor {
    /** @return the name stored as {@code processor} on payments, {@code stripe} */
    String name();

    /** @return the processor's customer id for the payer */
    String createCustomer(CustomerRequest request);

    /** @return a hosted page where the payer saves a payment method */
    HostedSession setupPaymentMethod(SetupRequest request);

    /** Charges a saved method with the payer absent. The answer is never a confirmation. */
    ChargeResult chargeOffSession(ChargeRequest request);

    /** @return a hosted page where the payer pays one invoice now, authenticating if their bank asks */
    HostedSession startHostedPayment(HostedPaymentRequest request);

    /** Gives money back on the account that took it. */
    RefundResult refund(RefundRequest request);

    /**
     * @param event an event the processor served when asked by id
     * @return its meaning for the ledger, or empty when it is not gym billing's
     */
    Optional<LedgerEvent> interpret(JsonNode event);

    /** @param payerId ours, sent as metadata */
    record CustomerRequest(String payerId, String name, String email, PaymentRoute route) {}

    /**
     * @param methods our method names the location turned on
     * @param currency the location's, upper case
     */
    record SetupRequest(
            String payerId,
            String customerRef,
            String currency,
            List<String> methods,
            PaymentRoute route,
            String successUrl,
            String cancelUrl) {}

    /**
     * @param paymentId ours, sent as metadata and as the idempotency key
     * @param amount minor units
     * @param method our name for the saved method
     */
    record ChargeRequest(
            String paymentId,
            String invoiceId,
            int amount,
            String currency,
            String customerRef,
            String methodRef,
            String method,
            PaymentRoute route,
            String description) {}

    /**
     * @param outcome {@link Outcome#PROCESSING} when the processor took the charge and its event will say how it ended
     * @param processorRef the processor's payment id, when it made one
     */
    record ChargeResult(Outcome outcome, String processorRef, String failureCode) {
        /** How an off-session charge was answered. */
        public enum Outcome {
            PROCESSING,
            FAILED,
            ACTION_REQUIRED
        }
    }

    record HostedPaymentRequest(
            String paymentId,
            String invoiceId,
            int amount,
            String currency,
            String customerRef,
            PaymentRoute route,
            String description,
            String returnUrl) {}

    /** @param ref the processor's session id */
    record HostedSession(String ref, String url) {}

    /**
     * @param refundId ours, sent as metadata and as the idempotency key
     * @param paymentRef the processor's payment id
     */
    record RefundRequest(String refundId, String paymentRef, int amount, PaymentRoute route) {}

    /** @param status {@link #SUCCEEDED}, {@link #PENDING} or {@link #FAILED} */
    record RefundResult(String processorRef, String status) {
        public static final String SUCCEEDED = "succeeded";
        public static final String PENDING = "pending";
        public static final String FAILED = "failed";
    }

    /** The processor could not be reached or refused the request. */
    class ProcessorException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public ProcessorException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
