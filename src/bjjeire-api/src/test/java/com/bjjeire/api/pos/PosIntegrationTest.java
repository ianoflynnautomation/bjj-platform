package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.membership.PlanPrice;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductSize;
import com.bjjeire.api.product.ProductStatus;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Helpers for point of sale's integration tests (spec 010 slice S9). Adds no Spring configuration, so the shared
 * context is reused. Plans, products and members are stored directly; sales go through the API. A reader payment is
 * confirmed only by an event the Connect door fetches by id, as in production (ADR-0025, ADR-0033).
 */
abstract class PosIntegrationTest extends MongoIntegrationTest {
    protected static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    protected static final String ACCOUNT = "acct_gympos";
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    protected static final String ADMIN = ApiRoutes.POS + "/admin";
    protected static final String READER_REF = "tmr_simulated_desk";

    private static final AtomicInteger EVENTS = new AtomicInteger();

    @BeforeEach
    void connectTheOrganisation() {
        ConnectTestSupport.connectCentral(mongoTemplate, ACCOUNT);
    }

    /** Gym, Billing and Point of sale on at every location; prices include tax, at 9% for plans and 23% for sales. */
    protected void posOn() {
        for (String feature : List.of("Gym", "Billing", "PointOfSale")) {
            assertThat(putFeature(feature, "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        ResponseEntity<String> settings = put(ApiRoutes.BILLING + "/admin/settings/" + HERE, """
                {"pricesIncludeTax":true,"taxRates":{"membership":900,"sale":2300},
                 "retryDays":[3,7],"methods":["card"]}
                """, OWNER_TOKEN);
        assertThat(settings.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    protected ResponseEntity<String> putFeature(String feature, String scope) {
        return put(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                "{\"scope\":\"%s\",\"version\":%d,\"confirmImpact\":true}".formatted(scope, featureVersion(feature)),
                OWNER_TOKEN);
    }

    protected long featureVersion(String feature) {
        for (JsonNode row : body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN))) {
            if (feature.equals(row.path("feature").asString())) {
                return row.path("version").asLong(0);
            }
        }
        return 0;
    }

    /** A plan of {@code kind} sold here at {@code amount} cents. @return its id */
    protected String plan(String kind, String name, int amount) {
        String planId = new ObjectId().toHexString();
        MembershipPlan.MembershipPlanBuilder builder = MembershipPlan.builder()
                .id(planId)
                .name(name)
                .kind(kind)
                .locationIds(List.of(HERE))
                .prices(List.of(new PlanPrice(HERE, amount, "EUR")))
                .anyOpenHours(true)
                .active(true);
        if (MembershipPlan.CLASS_PACK.equals(kind)) {
            builder.classCount(10);
        }
        if (MembershipPlan.FIXED_TERM.equals(kind)) {
            builder.period(MembershipPlan.MONTH).termPeriods(3);
        }
        mongoTemplate.insert(builder.build());
        return planId;
    }

    /** A published rash guard sold here, with {@code stock} of size M. @return its id */
    protected String rashGuard(int priceCents, int stock) {
        List<ProductSize> sizes = new ArrayList<>();
        sizes.add(ProductSize.builder().id(SizeId.M).stock(stock).held(0).build());
        return mongoTemplate
                .insert(Product.builder()
                        .slug("desk-rashguard-" + new ObjectId().toHexString())
                        .name("Harp Rashguard")
                        .kind(ProductKind.RASHGUARD)
                        .description("Long sleeve.")
                        .priceCents(priceCents)
                        .locationId(HERE)
                        .sizes(sizes)
                        .status(ProductStatus.PUBLISHED)
                        .version(1L)
                        .createdOnUtc(FIXED_NOW)
                        .build())
                .getId();
    }

    /** Units of the product's first size held by an unpaid checkout or an open desk sale. */
    protected int heldOf(String productId) {
        return mongoTemplate
                .findById(productId, Product.class)
                .getSizes()
                .getFirst()
                .getHeld();
    }

    /** Waits for the shop's listener to take a desk sale's merch off the shelf. */
    protected void awaitStock(String productId, int stock) {
        org.awaitility.Awaitility.await()
                .atMost(java.time.Duration.ofSeconds(10))
                .until(() -> stockOf(productId) == stock && heldOf(productId) == 0);
    }

    protected int stockOf(String productId) {
        return mongoTemplate
                .findById(productId, Product.class)
                .getSizes()
                .getFirst()
                .getStock();
    }

    /** A point-of-sale item through the API. @return its id */
    protected String item(String name, int price, int taxRate) {
        ResponseEntity<String> created =
                post(ADMIN + "/item", """
                {"locationId":"%s","name":"%s","price":%d,"taxRate":%d,"active":true}
                """.formatted(HERE, name, price, taxRate), MANAGER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    /** Pairs the simulated reader here. @return the paired reader's id */
    protected String reader() {
        ResponseEntity<String> paired = post(ADMIN + "/reader", """
                {"locationId":"%s","label":"Front desk","processorRef":"%s"}
                """.formatted(HERE, READER_REF), OWNER_TOKEN);
        assertThat(paired.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(paired).path("id").asString();
    }

    /** An active member paying for themselves. @return the member id */
    protected String member(String name, String email) {
        return member(name, email, email, HERE);
    }

    /** An active member whose payer may have another email, at a home location. @return the member id */
    protected String member(String name, String email, String payerEmail, String homeLocationId) {
        String memberId = new ObjectId().toHexString();
        String payerId = new ObjectId().toHexString();
        mongoTemplate.insert(Payer.builder()
                .id(payerId)
                .name(name)
                .email(payerEmail)
                .memberId(memberId)
                .memberIds(List.of(memberId))
                .build());
        mongoTemplate.insert(Member.builder()
                .id(memberId)
                .name(name)
                .email(email)
                .homeLocationId(homeLocationId)
                .payerId(payerId)
                .state(Member.ACTIVE)
                .build());
        return memberId;
    }

    protected ResponseEntity<String> startSale(String memberId, String linesJson, String token) {
        return post(
                ADMIN + "/sale",
                """
                {"locationId":"%s","memberId":%s,"lines":%s}
                """.formatted(HERE, memberId == null ? "null" : "\"" + memberId + "\"", linesJson),
                token);
    }

    /** A started sale. @return its body */
    protected JsonNode sale(String memberId, String linesJson) {
        ResponseEntity<String> started = startSale(memberId, linesJson, FRONT_DESK_TOKEN);
        assertThat(started.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(started);
    }

    protected ResponseEntity<String> cash(String saleId) {
        return post(ADMIN + "/sale/" + saleId + "/cash", "{}", FRONT_DESK_TOKEN);
    }

    protected ResponseEntity<String> card(String saleId, String readerId) {
        return post(ADMIN + "/sale/" + saleId + "/card", "{\"readerId\":\"%s\"}".formatted(readerId), FRONT_DESK_TOKEN);
    }

    protected JsonNode readSale(String saleId) {
        ResponseEntity<String> read = get(ADMIN + "/sale/" + saleId, FRONT_DESK_TOKEN);
        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
        return body(read);
    }

    /** Waits until the sale reaches {@code state}, as listeners finish after the request. */
    protected JsonNode awaitSale(String saleId, String state) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> state.equals(readSale(saleId).path("state").asString()));
        return readSale(saleId);
    }

    /** Stripe reports the reader took the card: {@code payment_intent.succeeded}, forwarded by id and fetched back. */
    protected String readerPaid(String paymentId) {
        return forward("payment_intent.succeeded", """
                {"id":"pi_desk_%s","object":"payment_intent","status":"succeeded",
                 "payment_method_types":["card_present"],
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s"}}
                """.formatted(paymentId, paymentId));
    }

    /** Stripe reports the reader's card was declined. */
    protected void readerDeclined(String paymentId) {
        forward("payment_intent.payment_failed", """
                {"id":"pi_desk_%s","object":"payment_intent","status":"requires_payment_method",
                 "last_payment_error":{"code":"card_declined","decline_code":"insufficient_funds"},
                 "metadata":{"bjjeireKind":"gymBilling","paymentId":"%s"}}
                """.formatted(paymentId, paymentId));
    }

    protected String forward(String type, String object) {
        String eventId = "evt_pos_" + EVENTS.incrementAndGet();
        String event = ConnectTestSupport.onAccount(ACCOUNT, """
                {"id":"%s","type":"%s","data":{"object":%s}}
                """.formatted(eventId, type, object));
        connectGateway.putEvent(ACCOUNT, eventId, event);
        ResponseEntity<String> forwarded =
                ConnectTestSupport.forward(restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, eventId, ACCOUNT);
        assertThat(forwarded.getStatusCode()).isEqualTo(HttpStatus.OK);
        return eventId;
    }

    protected void redeliver(String eventId) {
        assertThat(ConnectTestSupport.forward(restTemplate, ConnectTestSupport.PLATFORM_SERVICE_TOKEN, eventId, ACCOUNT)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    protected static String line(String kind, String refId, int quantity) {
        return "{\"kind\":\"%s\",\"refId\":\"%s\",\"quantity\":%d}".formatted(kind, refId, quantity);
    }

    protected static String productLine(String productId, int quantity) {
        return "{\"kind\":\"product\",\"refId\":\"%s\",\"sizeId\":\"M\",\"quantity\":%d}"
                .formatted(productId, quantity);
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
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
