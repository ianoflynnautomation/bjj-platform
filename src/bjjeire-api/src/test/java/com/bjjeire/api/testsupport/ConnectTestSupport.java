package com.bjjeire.api.testsupport;

import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.organisation.PaymentMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

/** Stripe Connect helpers for the payment integration tests (spec 007 slice 6). Adds no Spring configuration. */
public final class ConnectTestSupport {
    /** Must match bjj-platform.payments.connect-webhook-secret in src/test/resources/application.yml. */
    public static final String CONNECT_WEBHOOK_SECRET = "whsec_connect_integration_test_secret";

    /** Must match bjj-platform.payments.platform-service-token in src/test/resources/application.yml. */
    public static final String PLATFORM_SERVICE_TOKEN = "platform-service-token-for-tests";

    public static final String CONNECT_WEBHOOK = "/api/v1/stripe/connect-webhook";
    public static final String INTERNAL_STRIPE_EVENTS = "/internal/v1/stripe-events";
    public static final String SERVICE_TOKEN_HEADER = "X-Platform-Service-Token";

    private ConnectTestSupport() {}

    /** Connects {@code accountId} as the organisation's central account, as onboarding would once Stripe confirms. */
    public static void connectCentral(MongoTemplate mongoTemplate, String accountId) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(OrganisationIds.SETTINGS)),
                new Update().set("stripeAccountId", accountId),
                OrganisationSettings.class);
    }

    /** Connects {@code accountId} as one location's own account. */
    public static void connectLocation(MongoTemplate mongoTemplate, String locationId, String accountId) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(locationId)),
                new Update().set("stripeAccountId", accountId),
                OrganisationLocation.class);
    }

    /** Sets the payment mode directly, without the owner's confirmation step. */
    public static void setMode(MongoTemplate mongoTemplate, PaymentMode mode) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(OrganisationIds.SETTINGS)),
                new Update().set("paymentMode", mode),
                OrganisationSettings.class);
    }

    /** {@code eventJson} as Stripe serves it for a connected account: with a top-level {@code account}. */
    public static String onAccount(String account, String eventJson) {
        int brace = eventJson.indexOf('{');
        return eventJson.substring(0, brace + 1) + " \"account\": \"" + account + "\","
                + eventJson.substring(brace + 1);
    }

    /**
     * Puts the event on the account at Stripe, then delivers it to the Connect webhook signed with the Connect secret.
     */
    public static ResponseEntity<String> deliver(
            RestTemplate restTemplate,
            RecordingStripeConnectGateway stripe,
            String account,
            String eventId,
            String eventJson,
            Instant now) {
        String event = onAccount(account, eventJson);
        stripe.putEvent(account, eventId, event);
        return postConnectWebhook(restTemplate, event, signature(event, now, CONNECT_WEBHOOK_SECRET));
    }

    public static ResponseEntity<String> postConnectWebhook(
            RestTemplate restTemplate, String payload, String signatureHeader) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (signatureHeader != null) {
            headers.set("Stripe-Signature", signatureHeader);
        }
        return restTemplate.exchange(
                CONNECT_WEBHOOK, HttpMethod.POST, new HttpEntity<>(payload, headers), String.class);
    }

    public static ResponseEntity<String> forward(
            RestTemplate restTemplate, String serviceToken, String eventId, String account) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (serviceToken != null) {
            headers.set(SERVICE_TOKEN_HEADER, serviceToken);
        }
        String body = "{ \"eventId\": \"%s\", \"account\": \"%s\" }".formatted(eventId, account);
        return restTemplate.exchange(
                INTERNAL_STRIPE_EVENTS, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    }

    /** A {@code Stripe-Signature} header as Stripe builds it: HMAC-SHA256 over {@code timestamp.payload}. */
    public static String signature(String payload, Instant timestamp, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signed = timestamp.getEpochSecond() + "." + payload;
            String digest = HexFormat.of().formatHex(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));
            return "t=" + timestamp.getEpochSecond() + ",v1=" + digest;
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
