package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The owner connects the organisation's own Stripe account, central or per location, sees the platform fee, and
 * switches mode only with confirmation (spec 007 #9120, #9123, #9125).
 */
class PaymentSettingsIT extends MongoIntegrationTest {
    private static final String PAYMENTS = ApiRoutes.ORGANISATION + "/admin/payments";
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9120")
    void shouldShowTheFeeAndNoConnectedAccountBeforeAnythingIsSold() {
        JsonNode payments = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN));

        assertThat(payments.at("/mode").asString()).isEqualTo("CENTRAL");
        assertThat(payments.at("/feeBasisPoints").asInt()).isZero();
        assertThat(payments.at("/central/state").asString()).isEqualTo("NOT_CONNECTED");
        // Null fields are left out of the response.
        assertThat(payments.at("/central/locationId").isMissingNode()).isTrue();
        assertThat(payments.at("/locations")).hasSize(1);
        assertThat(payments.at("/locations/0/locationId").asString()).isEqualTo(HERE);
        assertThat(payments.at("/locations/0/state").asString()).isEqualTo("NOT_CONNECTED");
        assertThat(payments.at("/locations/0/sellingBlocked").asBoolean()).isFalse();
        // The fee is public too, for the settings page.
        assertThat(body(send(HttpMethod.GET, ApiRoutes.ORGANISATION, null, null))
                        .at("/feeBasisPoints")
                        .asInt())
                .isZero();
    }

    @Test
    @Tag("#9120")
    void shouldConnectTheCentralAccountOnlyOnceStripeReportsChargesEnabled() {
        ResponseEntity<String> started = send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", OWNER_TOKEN);

        assertThat(started.getStatusCode()).as(started.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.created()).hasSize(1);
        String account = connectGateway.created().getFirst().accountId();
        assertThat(connectGateway.created().getFirst().country()).isEqualTo("IE");
        assertThat(connectGateway.created().getFirst().email()).isEqualTo("desk@example.test");
        assertThat(body(started).at("/url").asString()).startsWith("https://connect.stripe.test/setup/" + account);
        // Stripe brings the owner back to the payments page they started from.
        assertThat(body(started).at("/url").asString())
                .endsWith("?return=http://localhost:5173/admin/payments?payments=return");
        // Stripe scopes idempotency keys to the platform account that every organisation and environment shares: the
        // key names this organisation and carries a stored nonce, so no other one can ever replay this account.
        String key = connectGateway.created().getFirst().idempotencyKey();
        assertThat(key).startsWith("connect-account-" + settings().getSlug() + "-organisation-");
        assertThat(settings().getStripeAccountRequestKey()).isEqualTo(key);
        // Started, not connected: nothing is paid to it yet.
        assertThat(settings().getStripeAccountId()).isNull();
        JsonNode pending = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN));
        assertThat(pending.at("/central/state").asString()).isEqualTo("PENDING");
        assertThat(pending.at("/central/stripeAccountId").isMissingNode()).isTrue();

        // Resuming onboarding reuses the same account.
        send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", OWNER_TOKEN);
        assertThat(connectGateway.created()).hasSize(1);

        connectGateway.enableCharges(account);
        JsonNode connected = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN));

        assertThat(connected.at("/central/state").asString()).isEqualTo("CONNECTED");
        assertThat(connected.at("/central/stripeAccountId").asString()).isEqualTo(account);
        assertThat(settings().getStripeAccountId()).isEqualTo(account);
        assertThat(settings().getPendingStripeAccountId()).isNull();
        assertThat(send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9120")
    void shouldConnectOneLocationsOwnAccount() {
        ResponseEntity<String> started =
                send(HttpMethod.POST, PAYMENTS + "/onboarding", "{ \"locationId\": \"" + HERE + "\" }", OWNER_TOKEN);

        assertThat(started.getStatusCode()).as(started.getBody()).isEqualTo(HttpStatus.OK);
        String account = connectGateway.created().getFirst().accountId();
        assertThat(connectGateway.created().getFirst().idempotencyKey()).contains(HERE);
        connectGateway.enableCharges(account);

        JsonNode payments = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN));

        assertThat(payments.at("/locations/0/state").asString()).isEqualTo("CONNECTED");
        assertThat(payments.at("/central/state").asString()).isEqualTo("NOT_CONNECTED");
        assertThat(mongoTemplate.findById(HERE, OrganisationLocation.class).getStripeAccountId())
                .isEqualTo(account);
        assertThat(send(
                                HttpMethod.POST,
                                PAYMENTS + "/onboarding",
                                "{ \"locationId\": \"aaaaaaaaaaaaaaaaaaaaaaaa\" }",
                                OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9120")
    void shouldAnswerBadGatewayAndKeepNothingWhenStripeCannotBeReached() {
        connectGateway.failAll(true);

        ResponseEntity<String> refused = send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", OWNER_TOKEN);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(body(refused).at("/type").asString()).isEqualTo("urn:bjjeire:payment-unavailable");
        assertThat(settings().getPendingStripeAccountId()).isNull();
        // The answer may have been lost after Stripe created the account: the retry must reuse the key.
        String key = settings().getStripeAccountRequestKey();
        assertThat(key).isNotNull();
        connectGateway.failAll(false);
        send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", OWNER_TOKEN);
        assertThat(connectGateway.created().getFirst().idempotencyKey()).isEqualTo(key);
        connectGateway.failAll(true);
        // A pending payee whose state cannot be read stays pending; the page still loads.
        assertThat(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{ \"locationId\": \"" + HERE + "\" }"})
    @Tag("#9120")
    void shouldSayStripeRefusedAndLetTheNextTryStartAfresh(String payee) {
        connectGateway.refuseAccounts(true);

        ResponseEntity<String> refused = send(HttpMethod.POST, PAYMENTS + "/onboarding", payee, OWNER_TOKEN);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(body(refused).at("/type").asString()).isEqualTo("urn:bjjeire:payment-setup-refused");
        assertThat(body(refused).at("/detail").asString())
                .contains("Stripe refused")
                .doesNotContain("could not be reached")
                .doesNotContain("(test)");

        // Stripe replays a refusal for its key, so once the cause is fixed only a new key can succeed.
        connectGateway.refuseAccounts(false);
        ResponseEntity<String> retried = send(HttpMethod.POST, PAYMENTS + "/onboarding", payee, OWNER_TOKEN);

        assertThat(retried.getStatusCode()).as(retried.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(connectGateway.created()).hasSize(1);
    }

    @Test
    @Tag("#9120")
    void shouldLeavePaymentAccountsToTheOwner() {
        for (String token : List.of(MANAGER_TOKEN, COACH_TOKEN, FRONT_DESK_TOKEN)) {
            assertThat(send(HttpMethod.GET, PAYMENTS, null, token).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(send(HttpMethod.POST, PAYMENTS + "/onboarding", "{}", token)
                            .getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(send(HttpMethod.PUT, PAYMENTS + "/mode", modeJson("PER_LOCATION", true, 0), token)
                            .getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(connectGateway.created()).isEmpty();
    }

    @Test
    @Tag("#9123")
    void shouldTellTheOwnerWhichLocationsCannotSellInPerLocationMode() {
        ConnectTestSupport.connectCentral(mongoTemplate, "acct_central");
        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);

        JsonNode payments = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN));

        assertThat(payments.at("/mode").asString()).isEqualTo("PER_LOCATION");
        assertThat(payments.at("/locations/0/state").asString()).isEqualTo("NOT_CONNECTED");
        assertThat(payments.at("/locations/0/sellingBlocked").asBoolean()).isTrue();
        assertThat(payments.at("/central/sellingBlocked").asBoolean()).isFalse();
    }

    @Test
    @Tag("#9125")
    void shouldSwitchModeOnlyWhenTheOwnerConfirms() {
        long version = body(send(HttpMethod.GET, PAYMENTS, null, OWNER_TOKEN))
                .at("/version")
                .asLong();

        ResponseEntity<String> unconfirmed =
                send(HttpMethod.PUT, PAYMENTS + "/mode", modeJson("PER_LOCATION", false, version), OWNER_TOKEN);
        assertThat(unconfirmed.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(body(unconfirmed).at("/errors/0/field").asString()).isEqualTo("Confirm");
        assertThat(send(HttpMethod.PUT, PAYMENTS + "/mode", modeJson("PER_LOCATION", true, version + 7), OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(settings().getPaymentMode()).isEqualTo(PaymentMode.CENTRAL);

        ResponseEntity<String> switched =
                send(HttpMethod.PUT, PAYMENTS + "/mode", modeJson("PER_LOCATION", true, version), OWNER_TOKEN);

        assertThat(switched.getStatusCode()).as(switched.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(body(switched).at("/mode").asString()).isEqualTo("PER_LOCATION");
        assertThat(body(switched).at("/version").asLong()).isEqualTo(version + 1);
        assertThat(settings().getPaymentMode()).isEqualTo(PaymentMode.PER_LOCATION);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .anySatisfy(entry -> assertThat(entry.getEntityType()).isEqualTo(OrganisationSettings.ENTITY_NAME));
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }

    private static String modeJson(String mode, boolean confirm, long version) {
        return "{ \"mode\": \"%s\", \"confirm\": %s, \"version\": %d }".formatted(mode, confirm, version);
    }

    private ResponseEntity<String> send(HttpMethod method, String path, String body, String token) {
        return restTemplate.exchange(path, method, jsonEntity(body, token), String.class);
    }

    private JsonNode body(ResponseEntity<String> response) {
        return objectMapper.readTree(response.getBody());
    }
}
