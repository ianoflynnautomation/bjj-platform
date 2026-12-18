package com.bjjeire.api.billing;

import com.bjjeire.api.billing.LedgerEvent.Kind;
import com.bjjeire.api.common.StripeMetadata;
import java.util.Optional;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/**
 * Reads a Stripe event as JSON into a {@link LedgerEvent}. Part of the Stripe adapter, kept apart from
 * {@link StripeProcessor} so it reads events without a Stripe client. Only objects whose metadata says gym billing are
 * read (ADR-0016).
 */
public final class StripeLedgerEvents {
    static final String SETUP_SUCCEEDED = "setup_intent.succeeded";
    static final String PAYMENT_SUCCEEDED = "payment_intent.succeeded";
    static final String PAYMENT_FAILED = "payment_intent.payment_failed";
    static final String SESSION_EXPIRED = "checkout.session.expired";
    static final String ABANDONED = "abandoned";
    /** Set on a hosted payment's PaymentIntent: a declined try there leaves the page open for another. */
    static final String HOSTED = "hosted";

    static final String REFUND_CREATED = "refund.created";
    static final String REFUND_UPDATED = "refund.updated";

    private StripeLedgerEvents() {}

    /** @return what the event means for the ledger, or empty when it is not gym billing's or changes nothing */
    public static Optional<LedgerEvent> interpret(JsonNode event, Function<String, String> savedMethod) {
        JsonNode object = event.at("/data/object");
        if (!StripeMetadata.KIND_GYM_BILLING.equals(text(object.at("/metadata/" + StripeMetadata.KIND)))) {
            return Optional.empty();
        }
        String type = text(event.at("/type"));
        if (type == null) {
            return Optional.empty();
        }
        String id = text(object.at("/id"));
        return switch (type) {
            case SETUP_SUCCEEDED -> Optional.of(savedMethod(object, id, savedMethod));
            case PAYMENT_SUCCEEDED -> Optional.of(payment(Kind.PAYMENT_SUCCEEDED, object, id, null));
            case PAYMENT_FAILED -> {
                if ("true".equals(text(object.at("/metadata/" + HOSTED)))) {
                    yield Optional.empty();
                }
                String decline = text(object.at("/last_payment_error/decline_code"));
                String code = decline != null ? decline : text(object.at("/last_payment_error/code"));
                yield Optional.of(payment(Kind.PAYMENT_FAILED, object, id, code));
            }
            case SESSION_EXPIRED ->
                text(object.at("/metadata/paymentId")) == null
                        ? Optional.empty()
                        : Optional.of(payment(Kind.PAYMENT_ABANDONED, object, id, ABANDONED));
            case REFUND_CREATED, REFUND_UPDATED -> refund(object, id);
            default -> Optional.empty();
        };
    }

    /** @return our name for a Stripe payment method type; a card in Apple Pay or Google Pay is a wallet */
    public static String method(String stripeType, boolean wallet) {
        return wallet && "card".equals(stripeType) ? Payment.WALLET : method(stripeType);
    }

    /** @return our name for a Stripe payment method type */
    public static String method(String stripeType) {
        if (stripeType == null) {
            return Payment.OTHER;
        }
        return switch (stripeType) {
            case "card" -> Payment.CARD;
            case "sepa_debit" -> Payment.SEPA_DEBIT;
            case "bacs_debit" -> Payment.BACS_DEBIT;
            case "us_bank_account" -> Payment.ACH_DEBIT;
            case "card_present" -> Payment.TERMINAL;
            default -> Payment.OTHER;
        };
    }

    /** @return Stripe's payment method type for one of our online methods; wallets are cards to Stripe */
    public static String processorMethod(String method) {
        return switch (method) {
            case Payment.SEPA_DEBIT -> "sepa_debit";
            case Payment.BACS_DEBIT -> "bacs_debit";
            case Payment.ACH_DEBIT -> "us_bank_account";
            default -> "card";
        };
    }

    /**
     * A saved method. A setup-mode Checkout lists every type it offered in {@code payment_method_types}, so the kind
     * comes from the saved PaymentMethod itself, which {@code savedMethod} looks up by id.
     */
    private static LedgerEvent savedMethod(JsonNode object, String id, Function<String, String> savedMethod) {
        String methodRef = text(object.at("/payment_method"));
        String method = methodRef == null ? null : savedMethod.apply(methodRef);
        if (method == null) {
            JsonNode offered = object.at("/payment_method_types");
            if (!offered.isArray() || offered.size() != 1) {
                throw new IllegalStateException("The saved payment method " + methodRef + " could not be looked up");
            }
            method = method(text(offered.get(0)));
        }
        return new LedgerEvent(
                Kind.METHOD_SAVED,
                Payment.STRIPE,
                text(object.at("/metadata/payerId")),
                null,
                null,
                id,
                text(object.at("/customer")),
                methodRef,
                method,
                null);
    }

    private static LedgerEvent payment(Kind kind, JsonNode object, String id, String failureCode) {
        return new LedgerEvent(
                kind,
                Payment.STRIPE,
                null,
                text(object.at("/metadata/paymentId")),
                null,
                id,
                null,
                null,
                null,
                failureCode);
    }

    private static Optional<LedgerEvent> refund(JsonNode object, String id) {
        String status = text(object.at("/status"));
        Kind kind;
        if ("succeeded".equals(status)) {
            kind = Kind.REFUND_SUCCEEDED;
        } else if ("failed".equals(status) || "canceled".equals(status)) {
            kind = Kind.REFUND_FAILED;
        } else {
            return Optional.empty();
        }
        return Optional.of(new LedgerEvent(
                kind,
                Payment.STRIPE,
                null,
                null,
                text(object.at("/metadata/refundId")),
                id,
                null,
                null,
                null,
                text(object.at("/failure_reason"))));
    }

    private static String text(JsonNode node) {
        return node == null
                        || node.isMissingNode()
                        || node.isNull()
                        || node.asString().isBlank()
                ? null
                : node.asString();
    }
}
