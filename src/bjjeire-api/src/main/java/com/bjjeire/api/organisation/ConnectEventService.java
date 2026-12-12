package com.bjjeire.api.organisation;

/**
 * Stripe Connect events (spec 007 slice 6, ADR-0025, research R10). Every event is fetched from Stripe by id before
 * anything is applied, so a message that only claims a payment confirms nothing (FR-013).
 */
public interface ConnectEventService {
    /**
     * The platform's Connect webhook, interim until 008: checks the signature, then processes the event id it names.
     */
    void handleWebhook(String payload, String signatureHeader);

    /** {@code /internal/v1/stripe-events}: checks the platform service token, then processes the event id. */
    void handleForwarded(String serviceToken, String eventId, String account);
}
