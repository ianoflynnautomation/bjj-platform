package com.bjjeire.api.common;

import tools.jackson.databind.JsonNode;

/**
 * A feature that applies Stripe events: registration and the shop. Each takes only objects of its own
 * {@link StripeMetadata#KIND} and records the event id in its own ledger, so the same event offered to both is applied
 * once by its owner (ADR-0016). The Connect event processing (spec 007 slice 6, ADR-0025) offers every event it fetched
 * from Stripe to each handler.
 */
public interface StripeEventHandler {
    /**
     * Applies one event that is known to come from Stripe: verified by signature, or fetched from Stripe by id.
     *
     * @param event the whole event, as Stripe serves it
     */
    void applyEvent(JsonNode event);
}
