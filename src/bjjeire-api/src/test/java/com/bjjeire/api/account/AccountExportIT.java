package com.bjjeire.api.account;

import static com.bjjeire.api.account.AccountTestData.profileJson;
import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionStatus;
import com.bjjeire.api.bjjeirecompetition.Division;
import com.bjjeire.api.bjjeirecompetition.DivisionResult;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.order.DeliveryAddress;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderDispatch;
import com.bjjeire.api.order.OrderLine;
import com.bjjeire.api.order.OrderPayment;
import com.bjjeire.api.order.OrderPaymentStatus;
import com.bjjeire.api.order.OrderRefund;
import com.bjjeire.api.order.OrderRefundStatus;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Download everything BJJ Éire holds about you (accounts User Story 6, research R7): one JSON file with the account's
 * details, competitor details, sign-ups and linked orders, and nothing about anyone else.
 */
class AccountExportIT extends MongoIntegrationTest {
    private static final String ME = ApiRoutes.ACCOUNT + "/me";
    private static final String EXPORT = ME + "/export";
    private static final String AOIFE = "aoife-export";
    private static final String COMPETITION_ID = "665624c1ad01ce465c6cf4a0";
    private static final String DIVISION_ID = "665624c1ad01ce465c6cf4a1";
    private static final String HER_SIGN_UP = "665624c1ad01ce465c6cf4a2";
    private static final String RIVAL_SIGN_UP = "665624c1ad01ce465c6cf4a3";
    private static final String CANCELLED_SIGN_UP = "665624c1ad01ce465c6cf4a4";
    private static final String RIVAL_NAME = "Ciarán Rival";
    private static final String ORGANISER_NAME = "organiser@bjjeire.test";

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * #7028: one JSON attachment with the basic details, competitor details, every sign-up with its payment, refund and
     * medal, and every linked order (owned and guest by verified email) with items, amounts, delivery and status.
     */
    @Test
    @Tag("#7028")
    void shouldDownloadOneJsonFileWithTheDetailsSignUpsAndLinkedOrders() throws Exception {
        String accountId = saveAccount(AOIFE);
        seedFinishedCompetitionWithHerGold(accountId);
        MerchOrder owned = mongoTemplate.insert(paidOrder("BJE-20260530-OWNED1", accountId, accountEmail(AOIFE)));
        MerchOrder guest = mongoTemplate.insert(paidOrder("BJE-20260529-GUEST1", null, accountEmail(AOIFE)));

        ResponseEntity<String> exported = export(accountToken(AOIFE));

        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exported.getHeaders().getContentType()).isNotNull();
        assertThat(exported.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON))
                .isTrue();
        assertThat(exported.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment")
                .contains("filename=\"bjjeire-account-data.json\"");
        // Personal data: never kept by a browser or proxy cache.
        assertThat(exported.getHeaders().getCacheControl()).contains("no-store");
        JsonNode body = objectMapper.readTree(exported.getBody());
        assertThat(body.at("/exportedAt").asString()).isEqualTo(FIXED_NOW.toString());

        assertThat(body.at("/account/email").asString()).isEqualTo(accountEmail(AOIFE));
        assertThat(body.at("/account/firstName").asString()).isEqualTo("Aoife");
        assertThat(body.at("/account/lastName").asString()).isEqualTo("Byrne");
        assertThat(body.at("/account/createdAt").asString()).isEqualTo(FIXED_NOW.toString());
        assertThat(body.at("/competitorDetails/dateOfBirth").asString()).isEqualTo("1990-04-12");
        assertThat(body.at("/competitorDetails/belt").asString()).isEqualTo("BLUE");
        assertThat(body.at("/competitorDetails/phone").asString()).isEqualTo("+353 87 123 4567");
        assertThat(body.at("/competitorDetails/address/city").asString()).isEqualTo("Dublin");

        JsonNode signUps = body.at("/competitionSignUps");
        assertThat(signUps.size()).isEqualTo(2);
        JsonNode gold = signUps.get(0);
        assertThat(gold.at("/id").asString()).isEqualTo(HER_SIGN_UP);
        assertThat(gold.at("/competitionName").asString()).isEqualTo("Autumn Open");
        assertThat(gold.at("/competitionDate").asString()).isEqualTo("2026-05-02");
        assertThat(gold.at("/status").asString()).isEqualTo("CONFIRMED");
        assertThat(gold.at("/displayName").asString()).isEqualTo("Aoife Byrne");
        assertThat(gold.at("/division/belt").asString()).isEqualTo("BLUE");
        assertThat(gold.at("/payment/amountCents").asInt()).isEqualTo(3000);
        assertThat(gold.at("/payment/status").asString()).isEqualTo("PAID");
        assertThat(gold.at("/payment/paidAt").asString()).isEqualTo("2026-04-01T10:00:00Z");
        assertThat(gold.at("/refund").isNull() || gold.at("/refund").isMissingNode())
                .isTrue();
        assertThat(gold.at("/medal").asString()).isEqualTo("GOLD");
        JsonNode cancelled = signUps.get(1);
        assertThat(cancelled.at("/id").asString()).isEqualTo(CANCELLED_SIGN_UP);
        assertThat(cancelled.at("/status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.at("/refund/amountCents").asInt()).isEqualTo(3000);
        assertThat(cancelled.at("/refund/status").asString()).isEqualTo("REFUNDED");
        assertThat(cancelled.at("/medal").isNull() || cancelled.at("/medal").isMissingNode())
                .isTrue();

        JsonNode orders = body.at("/orders");
        assertThat(orders.size()).isEqualTo(2);
        assertThat(orders.get(0).at("/id").asString()).isEqualTo(owned.getId());
        assertThat(orders.get(1).at("/id").asString()).isEqualTo(guest.getId());
        JsonNode order = orders.get(0);
        assertThat(order.at("/number").asString()).isEqualTo("BJE-20260530-OWNED1");
        assertThat(order.at("/status").asString()).isEqualTo("DISPATCHED");
        assertThat(order.at("/email").asString()).isEqualTo(accountEmail(AOIFE));
        assertThat(order.at("/lines/0/productName").asString()).isEqualTo("Harp rashguard");
        assertThat(order.at("/lines/0/size").asString()).isEqualTo("M");
        assertThat(order.at("/lines/0/quantity").asInt()).isEqualTo(2);
        assertThat(order.at("/lines/0/unitPriceCents").asInt()).isEqualTo(4500);
        assertThat(order.at("/itemsCents").asInt()).isEqualTo(9000);
        assertThat(order.at("/deliveryCents").asInt()).isEqualTo(500);
        assertThat(order.at("/totalCents").asInt()).isEqualTo(9500);
        assertThat(order.at("/currency").asString()).isEqualTo("EUR");
        assertThat(order.at("/address/name").asString()).isEqualTo("Aoife Byrne");
        assertThat(order.at("/address/town").asString()).isEqualTo("Galway");
        assertThat(order.at("/paidAt").asString()).isEqualTo("2026-05-29T12:00:00Z");
        assertThat(order.at("/dispatch/trackingReference").asString()).isEqualTo("AN123IE");
        assertThat(order.at("/refund/status").asString()).isEqualTo("FAILED");
    }

    /**
     * #7029: nobody else's data. No other competitor's name in her division, no other account's or released order, no
     * organiser name or note, and no payment provider id or URL. BJJ Éire holds no card details to leave out.
     */
    @Test
    @Tag("#7029")
    void shouldHoldNothingAboutAnyOtherPersonNoOrganiserFieldAndNoPaymentProviderId() {
        String accountId = saveAccount(AOIFE);
        String otherAccountId = saveAccount("brian-export");
        seedFinishedCompetitionWithHerGold(accountId);
        mongoTemplate.insert(paidOrder("BJE-20260530-OWNED1", accountId, accountEmail(AOIFE)));
        mongoTemplate.insert(paidOrder("BJE-20260530-BRIAN1", otherAccountId, accountEmail("brian-export")));
        mongoTemplate.insert(paidOrder("BJE-20260530-STRNGR", null, "stranger@example.test"));
        MerchOrder released = paidOrder("BJE-20260530-RELSED", null, accountEmail(AOIFE));
        released.setReleasedAt(FIXED_NOW.minus(Duration.ofDays(1)));
        mongoTemplate.insert(released);

        ResponseEntity<String> exported = export(accountToken(AOIFE));

        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exported.getBody())
                .contains("BJE-20260530-OWNED1")
                .doesNotContain(
                        RIVAL_NAME,
                        RIVAL_SIGN_UP,
                        "BJE-20260530-BRIAN1",
                        "BJE-20260530-STRNGR",
                        "BJE-20260530-RELSED",
                        accountEmail("brian-export"),
                        "stranger@example.test",
                        ORGANISER_NAME,
                        "card declined at the bank",
                        "cs_test_",
                        "pi_test_",
                        "re_test_",
                        "checkout.stripe.test",
                        "203.0.113.7",
                        accountId,
                        "issuer",
                        "subject",
                        "directoryObjectId",
                        "accountId");
    }

    /** FR-026: each export is recorded for the organiser by the account id alone, never the email or the name. */
    @Test
    @Tag("#7028")
    void shouldRecordEachExportWithoutPersonalData() {
        String accountId = saveAccount(AOIFE);

        assertThat(export(accountToken(AOIFE)).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountDataExported)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getActor()).isEqualTo("SELF");
                    assertThat(entry.getEntityType()).isEqualTo(Account.ENTITY_NAME);
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                    assertThat(entry.getAffectedCount()).isOne();
                });
        assertThat(mongoTemplate.findAll(Document.class, "AuditLog"))
                .allSatisfy(entry -> assertThat(entry.toJson()).doesNotContain(accountEmail(AOIFE), "Aoife"));
    }

    /**
     * R7: a few exports an hour per account; past that, 429 until the hour has passed. Another account is unaffected.
     */
    @Test
    @Tag("#7028")
    void shouldLimitExportsPerAccountPerHour() throws Exception {
        saveAccount(AOIFE);
        saveAccount("brian-export");
        String token = accountToken(AOIFE);
        for (int i = 0; i < 5; i++) {
            assertThat(export(token).getStatusCode()).as("export %d", i + 1).isEqualTo(HttpStatus.OK);
        }

        ResponseEntity<String> refused = export(token);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(objectMapper.readTree(refused.getBody()).at("/type").asString())
                .isEqualTo("urn:bjjeire:rate-limit-exceeded");
        assertThat(refused.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
        assertThat(mongoTemplate.count(
                        Query.query(Criteria.where("action").is(AuditAction.AccountDataExported)), AuditLogEntry.class))
                .isEqualTo(5);
        assertThat(export(accountToken("brian-export")).getStatusCode()).isEqualTo(HttpStatus.OK);
        // Exports older than an hour no longer count.
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("action").is(AuditAction.AccountDataExported)),
                org.springframework.data.mongodb.core.query.Update.update(
                        "timestampUtc", FIXED_NOW.minus(Duration.ofMinutes(61))),
                AuditLogEntry.class);
        assertThat(export(token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    /** Before the first save BJJ Éire holds nothing but what the sign-in vouches for: the export says so. */
    @Test
    @Tag("#7028")
    void shouldExportOnlyTheSignInEmailBeforeTheFirstSave() throws Exception {
        ResponseEntity<String> exported = export(accountToken(AOIFE));

        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(exported.getBody());
        assertThat(body.at("/account/email").asString()).isEqualTo(accountEmail(AOIFE));
        // The API leaves null fields out.
        assertThat(body.at("/account/firstName").isMissingNode()).isTrue();
        assertThat(body.at("/competitorDetails").isMissingNode()).isTrue();
        assertThat(body.at("/competitionSignUps").isArray()).isTrue();
        assertThat(body.at("/competitionSignUps").size()).isZero();
        assertThat(body.at("/orders").isArray()).isTrue();
        assertThat(body.at("/orders").size()).isZero();
        // Nothing is stored, so there is nothing to record.
        assertThat(mongoTemplate.count(new Query(), AuditLogEntry.class)).isZero();
    }

    @Test
    @Tag("#7028")
    void shouldRefuseAVisitorAndTheOrganiser() {
        assertThat(restTemplate
                        .exchange(EXPORT, HttpMethod.GET, jsonEntity(null, null), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(export("integration-test-token").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private void seedFinishedCompetitionWithHerGold(String accountId) {
        mongoTemplate.insert(BjjEireCompetition.builder()
                .id(COMPETITION_ID)
                .slug("autumn-open-export")
                .name("Autumn Open")
                .date(LocalDate.parse("2026-05-02"))
                .status(BjjEireCompetitionStatus.FINISHED)
                .version(0L)
                .divisions(List.of(Division.builder()
                        .id(DIVISION_ID)
                        .belt(com.bjjeire.api.bjjeirecompetition.Belt.BLUE)
                        .gender(com.bjjeire.api.bjjeirecompetition.Gender.FEMALE)
                        .result(DivisionResult.builder()
                                .goldRegistrationId(HER_SIGN_UP)
                                .silverRegistrationId(RIVAL_SIGN_UP)
                                .confirmedCompetitors(2)
                                .recordedBy(ORGANISER_NAME)
                                .build())
                        .build()))
                .build());
        mongoTemplate.insert(
                signUp(HER_SIGN_UP, accountId, "Aoife Byrne", "CONFIRMED", Instant.parse("2026-04-01T09:00:00Z"))
                        .append("active", true)
                        .append(
                                "payment",
                                new Document("checkoutSessionId", "cs_test_hers")
                                        .append("checkoutUrl", "https://checkout.stripe.test/hers")
                                        .append("paymentIntentId", "pi_test_hers")
                                        .append("amountCents", 3000)
                                        .append("currency", "EUR")
                                        .append("status", "PAID")
                                        .append("paidAt", java.util.Date.from(Instant.parse("2026-04-01T10:00:00Z")))),
                "BjjEireCompetitionRegistration");
        mongoTemplate.insert(
                signUp(RIVAL_SIGN_UP, "someone-else", RIVAL_NAME, "CONFIRMED", Instant.parse("2026-04-02T09:00:00Z"))
                        .append("active", true),
                "BjjEireCompetitionRegistration");
        mongoTemplate.insert(
                signUp(CANCELLED_SIGN_UP, accountId, "Aoife Byrne", "CANCELLED", Instant.parse("2026-03-01T09:00:00Z"))
                        .append("cancelledBy", "ADMIN")
                        .append(
                                "payment",
                                new Document("paymentIntentId", "pi_test_cancelled")
                                        .append("amountCents", 3000)
                                        .append("currency", "EUR")
                                        .append("status", "PAID"))
                        .append(
                                "refund",
                                new Document("refundId", "re_test_cancelled")
                                        .append("amountCents", 3000)
                                        .append("status", "REFUNDED")
                                        .append("failureReason", "card declined at the bank")),
                "BjjEireCompetitionRegistration");
    }

    /** The sign-up slice owns this collection; written by its documented fields (data-model.md). */
    private static Document signUp(String id, String accountId, String displayName, String status, Instant createdAt) {
        return new Document("_id", new org.bson.types.ObjectId(id))
                .append("competitionId", COMPETITION_ID)
                .append("divisionId", DIVISION_ID)
                .append("accountId", accountId)
                .append("status", status)
                .append("displayName", displayName)
                .append("academy", new Document("name", "Team X"))
                .append("createdAt", java.util.Date.from(createdAt));
    }

    private static MerchOrder paidOrder(String number, String accountId, String email) {
        Instant created =
                number.contains("GUEST") ? FIXED_NOW.minus(Duration.ofDays(3)) : FIXED_NOW.minus(Duration.ofDays(2));
        return MerchOrder.builder()
                .number(number)
                .accountId(accountId)
                .status(OrderStatus.DISPATCHED)
                .lines(List.of(OrderLine.builder()
                        .productId("665624c1ad01ce465c6cf4b0")
                        .productName("Harp rashguard")
                        .kind(ProductKind.RASHGUARD)
                        .sizeId(SizeId.M)
                        .quantity(2)
                        .unitPriceCents(4500)
                        .build()))
                .itemsCents(9000)
                .deliveryCents(500)
                .totalCents(9500)
                .email(email)
                .address(DeliveryAddress.builder()
                        .name("Aoife Byrne")
                        .line1("1 Quay Street")
                        .town("Galway")
                        .county("Galway")
                        .postcode("H91 X2Y3")
                        .country("IE")
                        .phone("+353 87 765 4321")
                        .build())
                .payment(OrderPayment.builder()
                        .checkoutSessionId("cs_test_" + number)
                        .checkoutUrl("https://checkout.stripe.test/" + number)
                        .paymentIntentId("pi_test_" + number)
                        .status(OrderPaymentStatus.PAID)
                        .paidAt(Instant.parse("2026-05-29T12:00:00Z"))
                        .build())
                .dispatch(OrderDispatch.builder()
                        .dispatchedAt(FIXED_NOW.minus(Duration.ofDays(1)))
                        .trackingReference("AN123IE")
                        .by(ORGANISER_NAME)
                        .build())
                .refund(OrderRefund.builder()
                        .refundId("re_test_" + number)
                        .amountCents(9500)
                        .status(OrderRefundStatus.FAILED)
                        .failureReason("card declined at the bank")
                        .requestedBy(ORGANISER_NAME)
                        .requestedAt(FIXED_NOW.minus(Duration.ofHours(1)))
                        .build())
                .clientIp("203.0.113.7")
                .createdOnUtc(created)
                .retainUntil(FIXED_NOW.plus(Duration.ofDays(2000)))
                .build();
    }

    private String saveAccount(String subject) {
        assertThat(restTemplate
                        .exchange(
                                ME,
                                HttpMethod.PUT,
                                jsonEntity(profileJson("Aoife"), accountToken(subject)),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        return mongoTemplate
                .findOne(Query.query(Criteria.where("subject").is(subject)), Account.class)
                .getId();
    }

    private ResponseEntity<String> export(String token) {
        return restTemplate.exchange(EXPORT, HttpMethod.GET, jsonEntity(null, token), String.class);
    }
}
