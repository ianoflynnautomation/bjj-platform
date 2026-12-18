package com.bjjeire.api.billing;

import com.bjjeire.api.common.StripeEventHandler;
import com.bjjeire.api.web.ApiProblems;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Gym billing's share of the Connect events (ADR-0025, ADR-0033). The Connect door has already fetched the event from
 * Stripe by id, so what arrives here is what Stripe holds. The processor reads it; anything that is not gym billing's
 * is left alone.
 */
@Component
public class BillingStripeEvents implements StripeEventHandler {
    private final PaymentProcessor processor;
    private final BillingLedger ledger;
    private final Clock clock;

    public BillingStripeEvents(PaymentProcessor processor, BillingLedger ledger, Clock clock) {
        this.processor = processor;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Override
    public void applyEvent(JsonNode event) {
        Optional<LedgerEvent> read;
        try {
            read = processor.interpret(event);
        } catch (PaymentProcessor.ProcessorException | IllegalStateException unread) {
            // Nothing is applied; a 503 asks the control plane to forward the event again.
            throw ApiProblems.serviceUnavailable("The payment processor could not be reached. Try again.");
        }
        read.ifPresent(ledgerEvent -> ledger.apply(ledgerEvent, clock.instant()));
    }
}
