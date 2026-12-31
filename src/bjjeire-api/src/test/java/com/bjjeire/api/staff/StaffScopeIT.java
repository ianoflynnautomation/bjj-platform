package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.account.CompetitorDetails;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.GeoCoordinates;
import com.bjjeire.api.common.Location;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.Gender;
import com.bjjeire.api.order.DeliveryAddress;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderLine;
import com.bjjeire.api.order.OrderPayment;
import com.bjjeire.api.order.OrderPaymentStatus;
import com.bjjeire.api.order.OrderRefund;
import com.bjjeire.api.order.OrderRefundStatus;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductSize;
import com.bjjeire.api.product.ProductStatus;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.registration.Payment;
import com.bjjeire.api.registration.PaymentStatus;
import com.bjjeire.api.registration.RegistrationStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * Spec 007 FR-001b, FR-004: a staff member sees and changes only their locations' records (#9102), and a coach or
 * front-desk login sees no athlete's personal details (#9107). The manager, coach and front desk work at the bootstrap
 * location ("here"); a second location ("there") belongs to nobody but the owner.
 */
class StaffScopeIT extends StaffIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;

    private String there;
    private Competition competitionHere;
    private Competition competitionThere;
    private Product productHere;
    private Product productThere;
    private MerchOrder orderHere;
    private MerchOrder orderThere;

    @BeforeEach
    void seedTwoLocations() {
        ResponseEntity<String> created =
                restTemplate.postForEntity(ApiRoutes.ORGANISATION + "/admin/location", jsonEntity("""
                        {"name":"Second Gym","address":{"street":"2 Main Street","postcode":"10001","city":"New York",
                         "country":"US"},"timeZone":"America/New_York","currency":"USD"}"""), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        there = body(created).at("/id").asString();

        competitionHere = competition("here-open", HERE);
        competitionThere = competition("there-open", there);
        Account aoife = mongoTemplate.insert(Account.builder()
                .issuer(ACCOUNT_ISSUER)
                .subject("aoife")
                .email("aoife@example.test")
                .firstName("Aoife")
                .lastName("Byrne")
                .competitorDetails(new CompetitorDetails(
                        null,
                        "IE",
                        LocalDate.of(1990, 4, 12),
                        Gender.FEMALE,
                        Belt.BLUE,
                        null,
                        null,
                        "+353 87 000 0000",
                        null))
                .createdOnUtc(FIXED_NOW)
                .build());
        signUp(competitionHere, aoife);
        signUp(competitionThere, aoife);
        productHere = product("here-tee", HERE);
        productThere = product("there-tee", there);
        orderHere = order("BJE-20260531-HERE01", HERE);
        orderThere = order("BJE-20260531-THERE1", there);
    }

    @Test
    @Tag("#9102")
    void shouldListOnlyTheManagersLocationsRecords() {
        assertThat(ids(get(ApiRoutes.COMPETITION + "/admin", MANAGER_TOKEN))).containsExactly(competitionHere.getId());
        assertThat(ids(get(ApiRoutes.PRODUCT + "/admin", MANAGER_TOKEN))).containsExactly(productHere.getId());
        assertThat(ids(get(ApiRoutes.ORDER + "/admin", MANAGER_TOKEN))).containsExactly(orderHere.getId());
        assertThat(body(get(ApiRoutes.COMPETITION + "/admin/registration", MANAGER_TOKEN))
                        .at("/data"))
                .extracting(row -> row.at("/competitionId").asString())
                .containsExactly(competitionHere.getId());
        assertThat(ids(get(ApiRoutes.ORGANISATION + "/admin/location", MANAGER_TOKEN)))
                .containsExactly(HERE);
        // Figures count only their locations too.
        assertThat(body(get(ApiRoutes.ORDER + "/admin/summary", MANAGER_TOKEN))
                        .at("/awaitingDispatch")
                        .asLong())
                .isEqualTo(1);
        assertThat(body(get(ApiRoutes.ORDER + "/admin/summary", OWNER_TOKEN))
                        .at("/awaitingDispatch")
                        .asLong())
                .isEqualTo(2);
        assertThat(body(get(ApiRoutes.COMPETITION + "/admin/summary", MANAGER_TOKEN))
                        .at("/openForSignUp")
                        .asLong())
                .isEqualTo(1);
        // The owner has every location.
        assertThat(ids(get(ApiRoutes.COMPETITION + "/admin", OWNER_TOKEN)))
                .containsExactlyInAnyOrder(competitionHere.getId(), competitionThere.getId());
        assertThat(ids(get(ApiRoutes.ORGANISATION + "/admin/location", OWNER_TOKEN)))
                .containsExactlyInAnyOrder(HERE, there);
    }

    /** The sales dashboard counts a manager's locations only: sales, best sellers and stock (#9102; #9124 later). */
    @Test
    @Tag("#9102")
    void shouldCountOnlyTheManagersLocationsOnTheSalesDashboard() {
        for (Product product : List.of(productHere, productThere)) {
            mongoTemplate.updateFirst(
                    org.springframework.data.mongodb.core.query.Query.query(
                            org.springframework.data.mongodb.core.query.Criteria.where("_id")
                                    .is(product.getId())),
                    new org.springframework.data.mongodb.core.query.Update()
                            .set(
                                    "sizes",
                                    List.of(ProductSize.builder()
                                            .id(SizeId.M)
                                            .stock(5)
                                            .build())),
                    Product.class);
        }
        String dashboard = ApiRoutes.ORDER + "/admin/dashboard?period=TODAY";

        JsonNode manager = body(get(dashboard, MANAGER_TOKEN));
        JsonNode owner = body(get(dashboard, OWNER_TOKEN));

        assertThat(manager.at("/orders").asLong()).isEqualTo(1);
        assertThat(manager.at("/takenCents").asLong()).isEqualTo(orderHere.getTotalCents());
        assertThat(manager.at("/byProduct/0/units").asInt()).isEqualTo(1);
        assertThat(manager.at("/stock"))
                .extracting(row -> row.at("/productId").asString())
                .containsExactly(productHere.getId());
        assertThat(owner.at("/orders").asLong()).isEqualTo(2);
        assertThat(owner.at("/takenCents").asLong()).isEqualTo(orderHere.getTotalCents() + orderThere.getTotalCents());
        assertThat(owner.at("/stock"))
                .extracting(row -> row.at("/productId").asString())
                .containsExactlyInAnyOrder(productHere.getId(), productThere.getId());
    }

    /**
     * With each location paid into its own account, the owner sees every account's figures, a manager only their own
     * location's, and a coach or front desk none (spec 007 FR-016, #9124).
     */
    @Test
    @Tag("#9124")
    void shouldShowSalesFiguresByAccountToOwnerAndManagerOnly() {
        com.bjjeire.api.testsupport.ConnectTestSupport.connectLocation(mongoTemplate, HERE, "acct_here");
        com.bjjeire.api.testsupport.ConnectTestSupport.connectLocation(mongoTemplate, there, "acct_there");
        com.bjjeire.api.testsupport.ConnectTestSupport.setMode(
                mongoTemplate, com.bjjeire.api.organisation.PaymentMode.PER_LOCATION);
        for (MerchOrder order : List.of(orderHere, orderThere)) {
            mongoTemplate.updateFirst(
                    org.springframework.data.mongodb.core.query.Query.query(
                            org.springframework.data.mongodb.core.query.Criteria.where("_id")
                                    .is(order.getId())),
                    new org.springframework.data.mongodb.core.query.Update()
                            .set("payment.stripeAccount", order == orderHere ? "acct_here" : "acct_there"),
                    MerchOrder.class);
        }
        String dashboard = ApiRoutes.ORDER + "/admin/dashboard?period=TODAY";

        assertThat(body(get(dashboard, OWNER_TOKEN)).at("/takenCents").asLong())
                .isEqualTo(orderHere.getTotalCents() + orderThere.getTotalCents());
        assertThat(body(get(dashboard, MANAGER_TOKEN)).at("/takenCents").asLong())
                .isEqualTo(orderHere.getTotalCents());
        assertThat(body(get(ApiRoutes.ORDER + "/admin", MANAGER_TOKEN))
                        .at("/data/0/stripeAccount")
                        .asString())
                .isEqualTo("acct_here");
        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            for (String figures :
                    List.of(dashboard, ApiRoutes.ORDER + "/admin/summary", ApiRoutes.COMPETITION + "/admin/summary")) {
                ResponseEntity<String> refused = get(figures, token);
                assertThat(refused.getStatusCode()).as(figures).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(body(refused).at("/reason").asString()).isEqualTo("role");
            }
        }
    }

    @Test
    @Tag("#9102")
    void shouldRefuseARecordAtAnotherLocationWithReasonLocation() {
        String competition = ApiRoutes.COMPETITION + "/" + competitionThere.getId();
        List<ResponseEntity<String>> refused = List.of(
                get(ApiRoutes.COMPETITION + "/admin/" + competitionThere.getId(), MANAGER_TOKEN),
                get(ApiRoutes.COMPETITION + "/admin/" + competitionThere.getId() + "/result", COACH_TOKEN),
                get(competition + "/registration", MANAGER_TOKEN),
                get(competition + "/registration?format=csv", FRONT_DESK_TOKEN),
                send(HttpMethod.POST, competition + "/finish", "", MANAGER_TOKEN),
                send(
                        HttpMethod.POST,
                        competition + "/team-merge",
                        "{\"kind\":\"AFFILIATION\",\"fromKeys\":[\"a\"],\"target\":\"b\"}",
                        COACH_TOKEN),
                get(ApiRoutes.PRODUCT + "/admin/" + productThere.getId(), MANAGER_TOKEN),
                send(
                        HttpMethod.POST,
                        ApiRoutes.PRODUCT + "/admin/" + productThere.getId() + "/hide",
                        "",
                        MANAGER_TOKEN),
                send(
                        HttpMethod.POST,
                        ApiRoutes.ORDER + "/admin/" + orderThere.getId() + "/dispatch",
                        "{}",
                        FRONT_DESK_TOKEN),
                send(
                        HttpMethod.POST,
                        ApiRoutes.ORDER + "/admin/" + orderThere.getId() + "/refund",
                        "{\"confirmDispatched\":false}",
                        MANAGER_TOKEN),
                send(HttpMethod.POST, ApiRoutes.COMPETITION, competitionJson(there), MANAGER_TOKEN));
        for (ResponseEntity<String> response : refused) {
            assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(body(response).at("/reason").asString())
                    .as(response.getBody())
                    .isEqualTo("location");
        }
        assertThat(mongoTemplate
                        .findById(competitionThere.getId(), Competition.class)
                        .getStatus())
                .isEqualTo(CompetitionStatus.PUBLISHED);
        assertThat(mongoTemplate.findById(orderThere.getId(), MerchOrder.class).getDispatch())
                .isNull();
        assertThat(mongoTemplate.findAll(Competition.class)).hasSize(2);
    }

    @Test
    @Tag("#9102")
    void shouldLetAManagerWorkAtTheirOwnLocation() {
        assertThat(get(ApiRoutes.COMPETITION + "/admin/" + competitionHere.getId(), MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(send(HttpMethod.POST, ApiRoutes.COMPETITION, competitionJson(HERE), MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(send(
                                HttpMethod.POST,
                                ApiRoutes.ORDER + "/admin/" + orderHere.getId() + "/dispatch",
                                "{}",
                                FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @Tag("#9107")
    void shouldHideAthletesPersonalDetailsFromCoachAndFrontDesk() {
        String list = ApiRoutes.COMPETITION + "/" + competitionHere.getId() + "/registration";
        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            JsonNode row = body(get(list, token)).at("/data/0");
            assertThat(row.at("/displayName").asString()).isNotBlank();
            assertThat(row.has("email")).as("email").isFalse();
            assertThat(row.has("phone")).as("phone").isFalse();
            assertThat(row.has("dateOfBirth")).as("dateOfBirth").isFalse();
            JsonNode across = body(get(ApiRoutes.COMPETITION + "/admin/registration", token))
                    .at("/data/0");
            assertThat(across.has("email")).isFalse();
            assertThat(get(list + "?format=csv", token).getBody())
                    .doesNotContain("aoife@example.test", "+353 87 000 0000", "1990-04-12");
        }
        for (String token : List.of(OWNER_TOKEN, MANAGER_TOKEN)) {
            JsonNode row = body(get(list, token)).at("/data/0");
            assertThat(row.at("/email").asString()).isEqualTo("aoife@example.test");
            assertThat(row.at("/phone").asString()).isEqualTo("+353 87 000 0000");
            assertThat(get(list + "?format=csv", token).getBody()).contains("aoife@example.test");
        }
    }

    @Test
    @Tag("#9107")
    void shouldShowFrontDeskTheDeliveryButNoContactDetails() {
        JsonNode order = body(get(ApiRoutes.ORDER + "/admin", FRONT_DESK_TOKEN)).at("/data/0");

        assertThat(order.at("/address/name").asString()).isEqualTo("Sean Shopper");
        assertThat(order.at("/address/line1").asString()).isEqualTo("1 Shop Street");
        assertThat(order.at("/lines/0/productName").asString()).isNotBlank();
        assertThat(order.has("email")).isFalse();
        assertThat(order.at("/address").has("phone")).isFalse();
        assertThat(get(ApiRoutes.ORDER + "/admin?format=csv", FRONT_DESK_TOKEN).getBody())
                .contains("1 Shop Street")
                .doesNotContain("shopper@example.test", "+353 1 000 0000");

        JsonNode owners = body(get(ApiRoutes.ORDER + "/admin", OWNER_TOKEN)).at("/data/0");
        assertThat(owners.at("/email").asString()).isEqualTo("shopper@example.test");
        assertThat(owners.at("/address/phone").asString()).isEqualTo("+353 1 000 0000");
    }

    /**
     * The division already names the gender and belt it is for, so the profile's own stay out, and money is not the
     * coach's or front desk's to see (FR-001b). The mismatch flag and the payment's status still tell them to ask.
     */
    @Test
    @Tag("#9107")
    void shouldHideTheProfileAndTheMoneyOfASignUpFromCoachAndFrontDesk() {
        mongoTemplate.updateMulti(
                new Query(),
                Update.update(
                                "payment",
                                Payment.builder()
                                        .status(PaymentStatus.PAID)
                                        .amountCents(2511)
                                        .stripeAccount("acct_here")
                                        .applicationFeeCents(25)
                                        .build())
                        .set("profileMismatch", true),
                CompetitionRegistration.class);
        String list = ApiRoutes.COMPETITION + "/" + competitionHere.getId() + "/registration";
        List<String> hidden = List.of("gender", "belt", "amountCents", "stripeAccount", "applicationFeeCents");

        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            for (String path : List.of(list, ApiRoutes.COMPETITION + "/admin/registration")) {
                JsonNode row = body(get(path, token)).at("/data/0");
                assertThat(hidden).as(path).noneMatch(row::has);
                assertThat(row.at("/profileMismatch").asBoolean()).isTrue();
                assertThat(row.at("/paymentStatus").asString()).isEqualTo("PAID");
            }
            assertThat(get(list + "?format=csv", token).getBody())
                    .contains("Aoife Byrne")
                    .doesNotContain("FEMALE", "BLUE", "2511");
        }
        for (String token : List.of(OWNER_TOKEN, MANAGER_TOKEN)) {
            JsonNode row = body(get(list, token)).at("/data/0");
            assertThat(hidden).allMatch(row::has);
            assertThat(row.at("/amountCents").asInt()).isEqualTo(2511);
            assertThat(get(list + "?format=csv", token).getBody()).contains("FEMALE", "BLUE", "2511");
        }
    }

    @Test
    @Tag("#9107")
    void shouldHideAnOrdersMoneyFromFrontDesk() {
        mongoTemplate.updateMulti(
                new Query(),
                new Update()
                        .set("payment.stripeAccount", "acct_here")
                        .set("payment.applicationFeeCents", 51)
                        .set(
                                "refund",
                                OrderRefund.builder()
                                        .status(OrderRefundStatus.PENDING)
                                        .amountCents(5150)
                                        .failureReason("Refund of 5150 on acct_here refused")
                                        .build()),
                MerchOrder.class);
        List<String> hidden =
                List.of("itemsCents", "deliveryCents", "totalCents", "stripeAccount", "applicationFeeCents");

        JsonNode order = body(get(ApiRoutes.ORDER + "/admin", FRONT_DESK_TOKEN)).at("/data/0");
        assertThat(hidden).noneMatch(order::has);
        assertThat(order.at("/lines/0").has("unitPriceCents")).isFalse();
        assertThat(order.at("/lines/0").has("lineCents")).isFalse();
        assertThat(order.at("/lines/0/quantity").asInt()).isEqualTo(1);
        assertThat(order.at("/refund").has("amountCents")).isFalse();
        assertThat(order.at("/refund").has("failureReason"))
                .as("Stripe's own words can name the account or the amount")
                .isFalse();
        assertThat(order.at("/refund/status").asString()).isEqualTo("PENDING");
        assertThat(order.at("/paymentStatus").asString()).isEqualTo("PAID");
        assertThat(get(ApiRoutes.ORDER + "/admin?format=csv", FRONT_DESK_TOKEN).getBody())
                .contains("Harp Rashguard")
                .doesNotContain("4500", "650", "5150");

        JsonNode managers = body(get(ApiRoutes.ORDER + "/admin", MANAGER_TOKEN)).at("/data/0");
        assertThat(hidden).allMatch(managers::has);
        assertThat(managers.at("/lines/0/unitPriceCents").asInt()).isEqualTo(4500);
        assertThat(managers.at("/refund/amountCents").asInt()).isEqualTo(5150);
        assertThat(managers.at("/refund/failureReason").asString()).contains("acct_here");

        ResponseEntity<String> dispatched = send(
                HttpMethod.POST, ApiRoutes.ORDER + "/admin/" + orderHere.getId() + "/dispatch", "{}", FRONT_DESK_TOKEN);
        assertThat(dispatched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(hidden).as("the dispatch response").noneMatch(body(dispatched)::has);
    }

    private List<String> ids(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        List<String> ids = new ArrayList<>();
        body(response).at("/data").forEach(row -> ids.add(row.at("/id").asString()));
        return ids;
    }

    private ResponseEntity<String> send(HttpMethod method, String path, String json, String token) {
        return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
    }

    private Competition competition(String slug, String locationId) {
        return mongoTemplate.insert(Competition.builder()
                .slug(slug)
                .name("Cup " + slug)
                .description("An in-house competition.")
                .locationId(locationId)
                .date(LocalDate.of(2026, 6, 27))
                .venue(new Location(
                        "1 Main Street", "Arena", new GeoCoordinates("Point", List.of(-6.26, 53.35), null, null)))
                .entryFeeCents(2500)
                .registrationOpensAt(FIXED_NOW.minusSeconds(86_400))
                .registrationClosesAt(FIXED_NOW.plusSeconds(86_400 * 10))
                .status(CompetitionStatus.PUBLISHED)
                .version(0L)
                .divisions(List.of())
                .build());
    }

    private void signUp(Competition competition, Account account) {
        mongoTemplate.insert(CompetitionRegistration.builder()
                .competitionId(competition.getId())
                .divisionId("dddddddddddddddddddddddd")
                .locationId(competition.getLocationId())
                .accountId(account.getId())
                .status(RegistrationStatus.AWAITING_PAYMENT)
                .active(true)
                .displayName("Aoife Byrne")
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    private Product product(String slug, String locationId) {
        return mongoTemplate.insert(Product.builder()
                .slug(slug)
                .name("Tee " + slug)
                .kind(ProductKind.RASHGUARD)
                .description("Long sleeve.")
                .priceCents(3000)
                .locationId(locationId)
                .photos(new ArrayList<>(List.of("a".repeat(64))))
                .sizes(new ArrayList<>())
                .status(ProductStatus.PUBLISHED)
                .version(1L)
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    private MerchOrder order(String number, String locationId) {
        return mongoTemplate.insert(MerchOrder.builder()
                .number(number)
                .status(OrderStatus.CONFIRMED)
                .locationId(locationId)
                .lines(new ArrayList<>(List.of(OrderLine.builder()
                        .productId("dddddddddddddddddddddddd")
                        .productName("Harp Rashguard")
                        .kind(ProductKind.RASHGUARD)
                        .sizeId(SizeId.M)
                        .quantity(1)
                        .unitPriceCents(4500)
                        .build())))
                .itemsCents(4500)
                .deliveryCents(650)
                .totalCents(5150)
                .email("shopper@example.test")
                .address(DeliveryAddress.builder()
                        .name("Sean Shopper")
                        .line1("1 Shop Street")
                        .town("Galway")
                        .county("Galway")
                        .postcode("H91 E2K3")
                        .country("IE")
                        .phone("+353 1 000 0000")
                        .build())
                .payment(OrderPayment.builder()
                        .status(OrderPaymentStatus.PAID)
                        .paidAt(FIXED_NOW)
                        .build())
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    private static String competitionJson(String locationId) {
        return """
            {
              "slug": "new-cup-%s",
              "locationId": "%s",
              "name": "New Cup",
              "date": "2026-06-27",
              "venue": { "venue": "National Arena" },
              "entryFeeCents": 2500,
              "registrationOpensAt": "2026-06-01T09:00:00Z",
              "registrationClosesAt": "2026-06-20T20:00:00Z",
              "divisions": []
            }
            """.formatted(locationId.substring(18), locationId);
    }
}
