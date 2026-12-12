package com.bjjeire.api.organisation;

import com.bjjeire.api.common.StripeEventHandler;
import com.bjjeire.api.common.StripeSecrets;
import com.bjjeire.api.common.StripeSignature;
import com.bjjeire.api.config.PaymentsProperties;
import com.bjjeire.api.organisation.StripeConnectGateway.ConnectGatewayException;
import com.bjjeire.api.web.ApiProblems;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Connect events, interim until the control plane (spec 007 research R10, plan Complexity Tracking). Both doors end in
 * {@link #process}: the event id is fetched from Stripe on the account it names, and only what Stripe serves is
 * applied. Registration and the shop apply their own objects through their existing ledgers, so a redelivery or an
 * event out of order is handled as ADR-0013 describes. Sub-record 008 moves the signature check to the control plane
 * and keeps the forwarded door.
 */
@Slf4j
@Service
public class ConnectEventServiceImpl implements ConnectEventService {
    static final String ACCOUNT_UPDATED = "account.updated";
    private static final Pattern EVENT_ID = Pattern.compile("evt_[A-Za-z0-9_]{1,255}");
    private static final Pattern ACCOUNT_ID = Pattern.compile("acct_[A-Za-z0-9]{1,255}");

    private final StripeConnectGateway connectGateway;
    private final PaymentSettingsService paymentSettings;
    private final List<StripeEventHandler> handlers;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String webhookSecret;
    private final byte[] serviceToken;

    public ConnectEventServiceImpl(
            StripeConnectGateway connectGateway,
            PaymentSettingsService paymentSettings,
            List<StripeEventHandler> handlers,
            ObjectMapper objectMapper,
            Clock clock,
            PaymentsProperties payments) {
        this.connectGateway = connectGateway;
        this.paymentSettings = paymentSettings;
        this.handlers = List.copyOf(handlers);
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.webhookSecret = payments.connectWebhookSecret();
        this.serviceToken = payments.platformServiceToken().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void handleWebhook(String payload, String signatureHeader) {
        if (!StripeSecrets.isConfigured(webhookSecret)) {
            log.error("Connect webhook refused: STRIPE_CONNECT_WEBHOOK_SECRET is blank or a placeholder");
            throw ApiProblems.serviceUnavailable("Payment confirmation is not configured.");
        }
        StripeSignature.Verdict verdict = StripeSignature.verify(payload, signatureHeader, webhookSecret, clock);
        if (!verdict.valid()) {
            log.warn("Connect webhook rejected: {} {}", verdict.outcome(), verdict.reason());
            throw ApiProblems.badRequest(
                    verdict.outcome() == StripeSignature.Outcome.MISSING
                            ? "The Stripe-Signature header is missing."
                            : "The Stripe-Signature header does not match the body.");
        }
        JsonNode event = read(payload);
        String eventId = text(event.at("/id"));
        String account = text(event.at("/account"));
        if (eventId == null) {
            throw ApiProblems.badRequest("The event has no id.");
        }
        if (account == null) {
            // The platform account's own event: registration's and the shop's endpoints receive those.
            log.debug("Connect webhook event {} names no connected account; ignored", eventId);
            return;
        }
        process(eventId, account);
    }

    @Override
    public void handleForwarded(String presentedToken, String eventId, String account) {
        if (serviceToken.length == 0) {
            log.error("Forwarded Stripe event refused: the platform service token is not configured");
            throw ApiProblems.serviceUnavailable("Forwarded payment events are not configured.");
        }
        byte[] presented = presentedToken == null ? new byte[0] : presentedToken.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(serviceToken, presented)) {
            throw ApiProblems.unauthorized("The platform service token is missing or wrong.");
        }
        process(eventId, account);
    }

    private static void requireStripeIds(String eventId, String account) {
        if (eventId == null || !EVENT_ID.matcher(eventId).matches()) {
            throw ApiProblems.validation("EventId", "Not a Stripe event id.", "INVALID_FORMAT");
        }
        if (account == null || !ACCOUNT_ID.matcher(account).matches()) {
            throw ApiProblems.validation("Account", "Not a Stripe account id.", "INVALID_FORMAT");
        }
    }

    private void process(String eventId, String account) {
        requireStripeIds(eventId, account);
        if (!paymentSettings.isKnownAccount(account)) {
            // Another organisation's account on the same platform: never ours to apply.
            log.info("Connect event {} for account {} is not this organisation's; ignored", eventId, account);
            return;
        }
        String served;
        try {
            served = connectGateway.fetchEvent(eventId, account);
        } catch (ConnectGatewayException failed) {
            if (failed.notFound()) {
                // Stripe does not hold it: a claim, not an event. Nothing is applied and nothing is retried.
                log.warn("Connect event {} on {} is unknown to Stripe; nothing applied", eventId, account);
                return;
            }
            log.error("Connect event {} could not be fetched: {}", eventId, failed.getMessage());
            throw ApiProblems.serviceUnavailable("Stripe could not be reached. Try again.");
        }
        JsonNode event = read(served);
        if (!eventId.equals(text(event.at("/id"))) || !account.equals(text(event.at("/account")))) {
            log.error("Stripe served event {} for another id or account; nothing applied", eventId);
            return;
        }
        if (ACCOUNT_UPDATED.equals(text(event.at("/type")))) {
            JsonNode object = event.at("/data/object");
            if (account.equals(text(object.at("/id")))) {
                paymentSettings.onAccountUpdated(
                        account, object.at("/charges_enabled").asBoolean(false));
            }
            return;
        }
        for (StripeEventHandler handler : handlers) {
            handler.applyEvent(event);
        }
    }

    private JsonNode read(String payload) {
        try {
            return objectMapper.readTree(payload);
        } catch (JacksonException unreadable) {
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
