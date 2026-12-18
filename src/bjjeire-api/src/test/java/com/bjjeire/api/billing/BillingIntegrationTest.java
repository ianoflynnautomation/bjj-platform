package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Helpers for gym billing's integration tests. Adds no Spring configuration, so the shared context is reused. Stripe is
 * {@code RecordingPaymentProcessor}; a payment is confirmed only by an event the Connect door fetches by id, as in
 * production (ADR-0013, ADR-0025, ADR-0033).
 */
abstract class BillingIntegrationTest extends MongoIntegrationTest {
    protected static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    protected static final String ACCOUNT = "acct_gymbilling";
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    protected static final String BILLING_ADMIN = ApiRoutes.BILLING + "/admin";

    private static final AtomicInteger EVENTS = new AtomicInteger();

    @Autowired
    protected BillingRun billingRun;

    @BeforeEach
    void connectTheOrganisation() {
        ConnectTestSupport.connectCentral(mongoTemplate, ACCOUNT);
    }

    /** Gym and Billing on at every location. */
    protected void billingOn() {
        assertThat(putFeature("Gym", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(putFeature("Billing", "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    protected ResponseEntity<String> putFeature(String feature, String scope) {
        long version = featureVersion(feature);
        return put(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                "{\"scope\":\"%s\",\"version\":%d}".formatted(scope, version),
                OWNER_TOKEN);
    }

    protected long featureVersion(String feature) {
        JsonNode features = body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN));
        for (JsonNode row : features) {
            if (feature.equals(row.path("feature").asString())) {
                return row.path("version").asLong(0);
            }
        }
        return 0;
    }

    /** A monthly plan at this location, in minor units. */
    protected String monthlyPlan(int amount, Integer signUpFee) {
        ResponseEntity<String> created =
                post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                {"name":"Monthly","kind":"recurring","locationIds":["%s"],
                 "prices":[{"locationId":"%s","amount":%d,"currency":"EUR"}],
                 "period":"month","signUpFee":%s,"trialDays":0,"anyOpenHours":true,"active":true}
                """.formatted(HERE, HERE, amount, signUpFee), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    /** One adult joining for themselves, with the waiver. */
    protected static String adultJoin(String planId, String name, String email, String discountCode) {
        return """
                {"locationId":"%s","planId":"%s",
                 "payer":{"name":"%s","email":"%s"},
                 "members":[{"name":"%s","email":"%s","self":true}],
                 "waiver":{"version":"2026-1","signedBy":"%s"},
                 "discountCode":%s}
                """.formatted(
                        HERE,
                        planId,
                        name,
                        email,
                        name,
                        email,
                        name,
                        discountCode == null ? "null" : "\"" + discountCode + "\"");
    }

    protected ResponseEntity<String> join(String json, String token) {
        return post(ApiRoutes.JOIN, json, token);
    }

    /** Joins, saves a card and confirms the first charge. @return the join result */
    protected JsonNode joinedAndPaid(String planId, String name, String email) {
        ResponseEntity<String> joined = join(adultJoin(planId, name, email, null), null);
        assertThat(joined.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode result = body(joined);
        saveMethod(result.path("payerId").asString(), "card");
        confirmLastCharge();
        return result;
    }

    /**
     * Stripe reports the payer's hosted setup finished: {@code setup_intent.succeeded} on the connected account,
     * forwarded by id and fetched back.
     */
    protected void saveMethod(String payerId, String stripeMethodType) {
        String customer = paymentProcessor.setups().stream()
                .filter(setup -> payerId.equals(setup.payerId()))
                .reduce((first, second) -> second)
                .orElseThrow()
                .customerRef();
        String methodRef = "pm_" + EVENTS.incrementAndGet();
        paymentProcessor.savedMethod(methodRef, StripeLedgerEvents.method(stripeMethodType, false));
        // As Stripe sends it: every type the setup page offered, whichever the payer chose.
        forward("setup_intent.succeeded", """
                {"id":"seti_%s","object":"setup_intent","customer":"%s","payment_method":"%s",
                 "payment_method_types":["card","sepa_debit","bacs_debit"],
                 "metadata":{"bjjeireKind":"gymBilling","payerId":"%s"}}
                """.formatted(EVENTS.get(), customer, methodRef, payerId));
    }

    /** Stripe reports the most recent charge succeeded. */
    protected void confirmLastCharge() {
        PaymentProcessor.ChargeRequest charge = paymentProcessor.charges().getLast();
        confirm(charge.paymentId(), "pi_confirmed_" + charge.paymentId());
    }

    protected void confirm(String paymentId, String paymentIntent) {
        forward("payment_intent.succeeded", """
                {"id":"%s","object":"payment_intent","status":"succeeded",
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s"}}
                """.formatted(paymentIntent, paymentId));
    }

    /** Puts the event on the account at Stripe and forwards its id, as the control plane does. */
    protected String forward(String type, String object) {
        String eventId = "evt_billing_" + EVENTS.incrementAndGet();
        String event = ConnectTestSupport.onAccount(ACCOUNT, """
                {"id":"%s","type":"%s","data":{"object":%s}}
                """.formatted(eventId, type, object));
        connectGateway.putEvent(ACCOUNT, eventId, event);
        ResponseEntity<String> forwarded =
                ConnectTestSupport.forward(restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, eventId, ACCOUNT);
        assertThat(forwarded.getStatusCode()).isEqualTo(HttpStatus.OK);
        return eventId;
    }

    /** Forwards an event already put at Stripe once more: a redelivery. */
    protected void redeliver(String eventId) {
        assertThat(ConnectTestSupport.forward(restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, eventId, ACCOUNT)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    protected JsonNode history(String memberId) {
        ResponseEntity<String> read = get(BILLING_ADMIN + "/member/" + memberId, OWNER_TOKEN);
        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(read);
    }

    protected JsonNode membershipOf(String memberId) {
        ResponseEntity<String> listed = get(ApiRoutes.MEMBERSHIP + "/admin?memberId=" + memberId, OWNER_TOKEN);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(listed).path("data").get(0);
    }

    /** The billing run on the morning of {@code day}, Dublin time. */
    protected void runOn(String day) {
        billingRun.runAt(Instant.parse(day + "T06:00:00Z"));
    }

    protected List<Invoice> invoicesFor(String payerId) {
        List<Invoice> invoices = new ArrayList<>(mongoTemplate.findAll(Invoice.class));
        invoices.removeIf(invoice -> !payerId.equals(invoice.getPayerId()));
        invoices.sort(java.util.Comparator.comparing(Invoice::getPeriodStart));
        return invoices;
    }

    protected static JsonNode body(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    protected ResponseEntity<String> post(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.POST, jsonEntity(json, token), String.class);
    }

    protected ResponseEntity<String> put(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    protected ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
