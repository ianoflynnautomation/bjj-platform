package com.bjjeire.api.registration;

import com.bjjeire.api.common.StripeEventHandler;
import com.bjjeire.api.common.StripeMetadata;
import com.bjjeire.api.common.StripeSecrets;
import com.bjjeire.api.common.StripeSignature;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.registration.RegistrationMetrics.WebhookRejection;
import com.bjjeire.api.web.ApiProblems;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Verifies the signature with Stripe's SDK, then reads the few fields it needs with Jackson rather than the SDK's event
 * model, so a change of Stripe API version cannot make an event unreadable. The event id goes into {@link StripeEvent}
 * first; when handling fails it is removed again, so Stripe's retry is handled.
 */
@Slf4j
@Service
public class StripeWebhookServiceImpl implements StripeWebhookService, StripeEventHandler {
    static final String SESSION_COMPLETED = "checkout.session.completed";
    static final String SESSION_ASYNC_SUCCEEDED = "checkout.session.async_payment_succeeded";
    static final String SESSION_EXPIRED = "checkout.session.expired";
    static final String SESSION_ASYNC_FAILED = "checkout.session.async_payment_failed";
    static final String REFUND_CREATED = "refund.created";
    static final String REFUND_UPDATED = "refund.updated";
    static final String REFUND_FAILED = "refund.failed";

    private static final Set<String> HANDLED = Set.of(
            SESSION_COMPLETED,
            SESSION_ASYNC_SUCCEEDED,
            SESSION_EXPIRED,
            SESSION_ASYNC_FAILED,
            REFUND_CREATED,
            REFUND_UPDATED,
            REFUND_FAILED);
    private static final Duration LEDGER_TTL = Duration.ofDays(30);

    private final RegistrationService registrationService;
    private final CancellationService cancellationService;
    private final MongoTemplate mongoTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String webhookSecret;
    private final RegistrationMetrics metrics;

    public StripeWebhookServiceImpl(
            RegistrationService registrationService,
            CancellationService cancellationService,
            MongoTemplate mongoTemplate,
            ObjectMapper objectMapper,
            Clock clock,
            BjjEireProperties properties,
            RegistrationMetrics metrics) {
        this.registrationService = registrationService;
        this.cancellationService = cancellationService;
        this.mongoTemplate = mongoTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.webhookSecret = properties.stripe().webhookSecret();
        this.metrics = metrics;
    }

    @Override
    public void handle(String payload, String signatureHeader) {
        if (!StripeSecrets.isConfigured(webhookSecret)) {
            // A public placeholder secret would let anyone sign a "paid" event. Stripe retries a 503.
            metrics.webhookRejected(WebhookRejection.UNCONFIGURED);
            log.error("Stripe webhook refused: STRIPE_WEBHOOK_SECRET is blank or a placeholder");
            throw ApiProblems.serviceUnavailable("Payment confirmation is not configured.");
        }
        verify(payload, signatureHeader);
        applyEvent(read(payload));
    }

    /**
     * Applies one event known to come from Stripe: this endpoint's verified delivery, or a Connect event fetched back
     * from Stripe by id (spec 007 slice 6, ADR-0025). Only this feature's objects are applied and recorded.
     */
    @Override
    public void applyEvent(JsonNode event) {
        String eventId = text(event.at("/id"));
        String type = text(event.at("/type"));
        if (eventId == null || type == null) {
            metrics.webhookRejected(WebhookRejection.MALFORMED);
            log.warn("Stripe webhook rejected: the event has no id or type");
            throw ApiProblems.badRequest("The event has no id or type.");
        }
        if (!HANDLED.contains(type)) {
            log.debug("Stripe event {} of type {} ignored", eventId, type);
            return;
        }
        String kind = text(event.at("/data/object/metadata/" + StripeMetadata.KIND));
        if (kind != null && !StripeMetadata.KIND_REGISTRATION.equals(kind)) {
            // The shop's or gym billing's object (ADR-0016, ADR-0033). Not recorded: its owner's ledger takes the
            // same event id. An object with no kind predates the shop and is registration's.
            log.debug("Stripe event {} belongs to {}; ignored", eventId, kind);
            return;
        }

        Instant now = clock.instant();
        try {
            mongoTemplate.insert(StripeEvent.builder()
                    .id(eventId)
                    .type(type)
                    .receivedAt(now)
                    .expiresAt(now.plus(LEDGER_TTL))
                    .handled(false)
                    .build());
        } catch (DuplicateKeyException seenBefore) {
            StripeEvent earlier = mongoTemplate.findById(eventId, StripeEvent.class);
            if (earlier != null && earlier.isHandled()) {
                log.info("Stripe event {} already handled", eventId);
                return;
            }
            // Recorded but never finished (a failure, or a pod that died): apply it now.
            log.warn("Stripe event {} was recorded but not finished; applying it again", eventId);
        }

        // A failure propagates: the webhook answers 5xx, the entry stays unhandled, and Stripe's retry applies it.
        dispatch(type, event.at("/data/object"));
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(eventId)), Update.update("handled", true), StripeEvent.class);
    }

    private void dispatch(String type, JsonNode object) {
        if (type.startsWith("refund.")) {
            // Matched by the metadata the refund was created with, never by email (contracts/stripe-webhook.md).
            cancellationService.onRefundUpdated(
                    text(object.at("/metadata/registrationId")),
                    text(object.at("/id")),
                    REFUND_FAILED.equals(type) ? "failed" : text(object.at("/status")),
                    text(object.at("/failure_reason")));
            return;
        }
        JsonNode session = object;
        String registrationId = text(session.at("/client_reference_id"));
        if (registrationId == null) {
            registrationId = text(session.at("/metadata/registrationId"));
        }
        String sessionId = text(session.at("/id"));
        switch (type) {
            case SESSION_COMPLETED, SESSION_ASYNC_SUCCEEDED -> {
                if (!"paid".equals(text(session.at("/payment_status")))) {
                    // A delayed payment method: Stripe sends async_payment_succeeded when the money arrives.
                    log.info("Checkout session {} completed but not yet paid", sessionId);
                    return;
                }
                registrationService.onCheckoutPaid(registrationId, sessionId, text(session.at("/payment_intent")));
            }
            case SESSION_EXPIRED, SESSION_ASYNC_FAILED ->
                registrationService.onCheckoutExpired(registrationId, sessionId);
            default -> log.debug("Stripe event type {} not handled", type);
        }
    }

    private void verify(String payload, String signatureHeader) {
        StripeSignature.Verdict verdict = StripeSignature.verify(payload, signatureHeader, webhookSecret, clock);
        if (verdict.valid()) {
            return;
        }
        metrics.webhookRejected(WebhookRejection.SIGNATURE);
        if (verdict.outcome() == StripeSignature.Outcome.MISSING) {
            log.warn("Stripe webhook rejected: no Stripe-Signature header");
            throw ApiProblems.badRequest("The Stripe-Signature header is missing.");
        }
        log.warn("Stripe webhook rejected: {}", verdict.reason());
        throw ApiProblems.badRequest("The Stripe-Signature header does not match the body.");
    }

    private JsonNode read(String payload) {
        try {
            return objectMapper.readTree(payload);
        } catch (JacksonException unreadable) {
            metrics.webhookRejected(WebhookRejection.MALFORMED);
            log.warn("Stripe webhook rejected: the signed body is not JSON");
            throw ApiProblems.badRequest("The event body is not JSON.");
        }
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
