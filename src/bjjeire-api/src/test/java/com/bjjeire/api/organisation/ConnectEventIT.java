package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.testsupport.ConnectTestSupport;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * The Connect webhook (interim until 008) and the internal event route: a delivery is trusted only for its event id,
 * which is fetched back from Stripe on the account it names (spec 007 T105, ADR-0025, FR-013).
 */
class ConnectEventIT extends MongoIntegrationTest {
    private static final String PENDING = "acct_pending";

    private static String accountUpdated(String eventId, String account, boolean chargesEnabled) {
        return ConnectTestSupport.onAccount(account, """
                {
                  "id": "%s",
                  "object": "event",
                  "type": "account.updated",
                  "data": { "object": { "id": "%s", "object": "account", "charges_enabled": %s } }
                }""".formatted(eventId, account, chargesEnabled));
    }

    private void startOnboarding() {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(OrganisationIds.SETTINGS)),
                new Update().set("pendingStripeAccountId", PENDING),
                OrganisationSettings.class);
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }

    @Test
    @Tag("#9120")
    void shouldConnectAPendingAccountWhenStripeReportsChargesEnabled() {
        startOnboarding();
        String event = accountUpdated("evt_account_ready", PENDING, true);
        connectGateway.putEvent(PENDING, "evt_account_ready", event);

        ResponseEntity<String> delivered = ConnectTestSupport.postConnectWebhook(
                restTemplate,
                event,
                ConnectTestSupport.signature(event, FIXED_NOW, ConnectTestSupport.CONNECT_WEBHOOK_SECRET));

        assertThat(delivered.getStatusCode()).as(delivered.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.fetches()).containsExactly(PENDING + "/evt_account_ready");
        assertThat(settings().getStripeAccountId()).isEqualTo(PENDING);
        assertThat(settings().getPendingStripeAccountId()).isNull();
    }

    @Test
    @Tag("#9121")
    void shouldRefuseADeliveryWithoutAValidSignatureAndFetchNothing() {
        startOnboarding();
        String event = accountUpdated("evt_unsigned", PENDING, true);
        connectGateway.putEvent(PENDING, "evt_unsigned", event);

        ResponseEntity<String> unsigned = ConnectTestSupport.postConnectWebhook(restTemplate, event, null);
        ResponseEntity<String> wrongSecret = ConnectTestSupport.postConnectWebhook(
                restTemplate, event, ConnectTestSupport.signature(event, FIXED_NOW, "whsec_someone_else"));

        assertThat(unsigned.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(wrongSecret.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(connectGateway.fetches()).isEmpty();
        assertThat(settings().getStripeAccountId()).isNull();
    }

    @Test
    @Tag("#9121")
    void shouldTrustOnlyWhatStripeServesNotWhatTheBodySays() {
        startOnboarding();
        // Stripe holds the event with charges still disabled; the signed body claims otherwise.
        connectGateway.putEvent(PENDING, "evt_claims", accountUpdated("evt_claims", PENDING, false));
        String claimed = accountUpdated("evt_claims", PENDING, true);

        ConnectTestSupport.postConnectWebhook(
                restTemplate,
                claimed,
                ConnectTestSupport.signature(claimed, FIXED_NOW, ConnectTestSupport.CONNECT_WEBHOOK_SECRET));

        assertThat(settings().getStripeAccountId()).isNull();
        assertThat(settings().getPendingStripeAccountId()).isEqualTo(PENDING);
    }

    @Test
    @Tag("#9121")
    void shouldIgnoreAnEventForAnAccountThatIsNotThisOrganisations() {
        String event = accountUpdated("evt_other_org", "acct_other", true);
        connectGateway.putEvent("acct_other", "evt_other_org", event);

        ResponseEntity<String> delivered = ConnectTestSupport.postConnectWebhook(
                restTemplate,
                event,
                ConnectTestSupport.signature(event, FIXED_NOW, ConnectTestSupport.CONNECT_WEBHOOK_SECRET));

        assertThat(delivered.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.fetches()).isEmpty();
        assertThat(settings().getStripeAccountId()).isNull();
    }

    @Test
    @Tag("#9121")
    void shouldAskStripeToRetryWhenTheEventCannotBeFetched() {
        startOnboarding();
        String event = accountUpdated("evt_offline", PENDING, true);
        connectGateway.putEvent(PENDING, "evt_offline", event);
        connectGateway.failAll(true);

        ResponseEntity<String> delivered = ConnectTestSupport.postConnectWebhook(
                restTemplate,
                event,
                ConnectTestSupport.signature(event, FIXED_NOW, ConnectTestSupport.CONNECT_WEBHOOK_SECRET));

        assertThat(delivered.getStatusCode().is5xxServerError()).isTrue();
        assertThat(settings().getStripeAccountId()).isNull();
    }

    @Test
    @Tag("#9121")
    void shouldProcessAForwardedEventIdOnlyWithThePlatformServiceToken() {
        startOnboarding();
        connectGateway.putEvent(PENDING, "evt_forwarded", accountUpdated("evt_forwarded", PENDING, true));

        assertThat(ConnectTestSupport.forward(restTemplate, null, "evt_forwarded", PENDING)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ConnectTestSupport.forward(restTemplate, "wrong-token", "evt_forwarded", PENDING)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        // A staff token is not the platform's service token.
        assertThat(restTemplate
                        .postForEntity(
                                ConnectTestSupport.INTERNAL_STRIPE_EVENTS,
                                jsonEntity("{ \"eventId\": \"evt_forwarded\", \"account\": \"" + PENDING + "\" }"),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(connectGateway.fetches()).isEmpty();

        ResponseEntity<String> processed = ConnectTestSupport.forward(
                restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, "evt_forwarded", PENDING);

        assertThat(processed.getStatusCode()).as(processed.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.fetches()).containsExactly(PENDING + "/evt_forwarded");
        assertThat(settings().getStripeAccountId()).isEqualTo(PENDING);
    }

    @Test
    @Tag("#9121")
    void shouldRefuseAForwardedIdThatIsNotAStripeId() {
        ResponseEntity<String> refused = ConnectTestSupport.forward(
                restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, "../v1/charges", PENDING);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(connectGateway.fetches()).isEmpty();
    }
}
