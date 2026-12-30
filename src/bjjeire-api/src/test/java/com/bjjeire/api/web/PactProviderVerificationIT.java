package com.bjjeire.api.web;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactBroker;
import au.com.dius.pact.provider.junitsupport.loader.PactBrokerConsumerVersionSelectors;
import au.com.dius.pact.provider.junitsupport.loader.SelectorBuilder;
import au.com.dius.pact.provider.spring.junit5.PactVerificationSpringProvider;
import com.bjjeire.api.account.Academy;
import com.bjjeire.api.account.Account;
import com.bjjeire.api.common.GeoCoordinates;
import com.bjjeire.api.common.Location;
import com.bjjeire.api.competition.AgeCategory;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.Discipline;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import com.bjjeire.api.order.DeliveryAddress;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderLine;
import com.bjjeire.api.order.OrderPayment;
import com.bjjeire.api.order.OrderPaymentStatus;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.order.ShopSettings;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductSize;
import com.bjjeire.api.product.ProductStatus;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.registration.Payment;
import com.bjjeire.api.registration.PaymentStatus;
import com.bjjeire.api.registration.RegistrationStatus;
import com.bjjeire.api.staff.StaffLink;
import com.bjjeire.api.staff.StaffLinkPurpose;
import com.bjjeire.api.staff.SupportGrant;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Replays pacts from the Pact Broker against this API. Excluded from the default Failsafe run. CI publishes the SPA
 * pact, then runs this with {@code -Ppact-provider}. The provider name is this service. A later service uses its own
 * {@code @Provider} and the same broker (ADR-0027).
 *
 * <p>The provider is this process: the real API, on a random port, with MongoDB from the shared Testcontainers replica
 * set. The broker is not started here. Compose owns it, and this test only reads the pacts it holds.
 */
@Provider("BjjEireApi")
@PactBroker
class PactProviderVerificationIT extends MongoIntegrationTest {

    /** Latest consumer version tagged {@code contract}. The broker loader calls this. */
    @PactBrokerConsumerVersionSelectors
    public static SelectorBuilder consumerVersionSelectors() {
        return new SelectorBuilder().latestTag("contract");
    }

    private static final String SIGN_UP_COMPETITION_ID = "0123456789abcdef0123aaaa";
    private static final String SIGN_UP_DIVISION_ID = "0123456789abcdef0123cccc";
    private static final String SIGN_UP_OTHER_DIVISION_ID = "0123456789abcdef0123eeee";
    private static final String SIGN_UP_REGISTRATION_ID = "0123456789abcdef0123bbbb";

    /** The one-time link token the staff sign-in interaction redeems. */
    private static final String STAFF_LINK_TOKEN = "pact-sign-in-link";

    /** The bearer value a pact carries where the SPA sends a staff token. */
    private static final String PACT_STAFF_AUTHORIZATION = "Bearer staff-token";

    @LocalServerPort
    private int port;

    @BeforeEach
    void targetRunningApi(PactVerificationContext context) {
        if (context != null) {
            context.setTarget(new HttpTestTarget("localhost", port));
        }
    }

    @TestTemplate
    @ExtendWith(PactVerificationSpringProvider.class)
    void verifyConsumerInteraction(PactVerificationContext context, HttpRequest request) {
        sendTheOwnersToken(request);
        context.verifyInteraction();
    }

    /**
     * A staff token is signed with the organisation's own key and lasts 15 minutes (ADR-0024), so the pact names a
     * placeholder and the request carries the owner's real token.
     */
    private static void sendTheOwnersToken(HttpRequest request) {
        var authorization = request.getFirstHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && PACT_STAFF_AUTHORIZATION.equals(authorization.getValue())) {
            request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + OWNER_TOKEN);
        }
    }

    @State("confirmed sign-ups name academies")
    void confirmedSignUpsNameAcademies() {
        // Spec 006, #9013: suggestions come from confirmed sign-ups only.
        mongoTemplate.insert(
                new org.bson.Document("competitionId", "0123456789abcdef0123aaaa")
                        .append("divisionId", "d1")
                        .append("status", "CONFIRMED")
                        .append("displayName", "Pact Competitor")
                        .append("academy", new org.bson.Document("name", "Gym X")),
                CompetitionRegistration.ENTITY_NAME);
    }

    @State("a published product exists")
    void aPublishedProductExists() {
        mongoTemplate.insert(Product.builder()
                .id("0123456789abcdef0123dddd")
                .slug("pact-rashguard")
                .name("Pact Rashguard")
                .kind(ProductKind.RASHGUARD)
                .description("Long sleeve.")
                .priceCents(4500)
                .photos(List.of("a".repeat(64)))
                .sizes(List.of(ProductSize.builder().id(SizeId.M).stock(3).build()))
                .status(ProductStatus.PUBLISHED)
                .version(1L)
                .build());
    }

    @State("the shop charges for delivery")
    void theShopChargesForDelivery() {
        mongoTemplate.insert(ShopSettings.builder()
                .id(ShopSettings.ID)
                .deliveryFeeCents(650)
                .version(1L)
                .build());
    }

    @State("an account holder with a confirmed order is signed in")
    void anAccountHolderWithAConfirmedOrderIsSignedIn() {
        Account holder = mongoTemplate.insert(Account.builder()
                .issuer(ACCOUNT_ISSUER)
                .subject(ACCOUNT_SUBJECT)
                .email("pact@example.test")
                .firstName("Pact")
                .lastName("Shopper")
                .build());
        mongoTemplate.insert(MerchOrder.builder()
                .id("0123456789abcdef0123ffff")
                .number("BJE-20260531-ABCDEF")
                .accountId(holder.getId())
                .status(OrderStatus.CONFIRMED)
                .lines(new java.util.ArrayList<>(List.of(OrderLine.builder()
                        .productId("0123456789abcdef0123dddd")
                        .productName("Pact Rashguard")
                        .kind(ProductKind.RASHGUARD)
                        .sizeId(SizeId.M)
                        .quantity(1)
                        .unitPriceCents(4500)
                        .build())))
                .itemsCents(4500)
                .deliveryCents(650)
                .totalCents(5150)
                .email("pact@example.test")
                .address(DeliveryAddress.builder()
                        .name("Pact Shopper")
                        .line1("1 Shop Street")
                        .town("Galway")
                        .county("Galway")
                        .postcode("H91 E2K3")
                        .country("IE")
                        .build())
                .payment(OrderPayment.builder()
                        .status(OrderPaymentStatus.PAID)
                        .paidAt(FIXED_NOW)
                        .build())
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    @State("a published competition exists")
    void aPublishedCompetitionExists() {
        mongoTemplate.insert(Competition.builder()
                .slug("pact-competition")
                .name("Pact Competition")
                .date(LocalDate.parse("2026-06-27"))
                .venue(location())
                .entryFeeCents(2500)
                .registrationOpensAt(Instant.parse("2026-05-01T09:00:00Z"))
                .registrationClosesAt(Instant.parse("2026-06-20T20:00:00Z"))
                .status(CompetitionStatus.PUBLISHED)
                .divisions(List.of(Division.builder()
                        .id("0123456789abcdef01234567")
                        .discipline(Discipline.GI)
                        .gender(Gender.MALE)
                        .ageCategory(AgeCategory.ADULT)
                        .belt(Belt.WHITE)
                        .weightClass("-76 kg")
                        .build()))
                .build());
    }

    @State("a competitor is signed in")
    void aCompetitorIsSignedIn() {
        // The stub decoder turns the interaction's bearer value into a competitor; no profile yet.
    }

    @State("a competitor with a profile is signed in")
    void aCompetitorWithAProfileIsSignedIn() {
        mongoTemplate.insert(Account.builder()
                .issuer(ACCOUNT_ISSUER)
                .subject(ACCOUNT_SUBJECT)
                .email("pact@example.test")
                .firstName("Aoife")
                .lastName("Byrne")
                .competitorDetails(new com.bjjeire.api.account.CompetitorDetails(
                        null,
                        "IE",
                        LocalDate.parse("1990-04-12"),
                        Gender.FEMALE,
                        Belt.BLUE,
                        new Academy("Team X"),
                        "Alliance",
                        null,
                        null))
                .build());
    }

    @State("a competitor with a profile and a competition open for sign-up")
    void aCompetitorWithAProfileAndACompetitionOpenForSignUp() {
        aCompetitorWithAProfileIsSignedIn();
        insertSignUpCompetition();
    }

    @State("a competitor with an unpaid sign-up")
    void aCompetitorWithAnUnpaidSignUp() {
        aCompetitorWithAProfileIsSignedIn();
        insertSignUpCompetition();
        Account competitor =
                mongoTemplate.findOne(new org.springframework.data.mongodb.core.query.Query(), Account.class);
        insertRegistration(competitor.getId(), RegistrationStatus.AWAITING_PAYMENT);
    }

    @State("a competitor with a confirmed sign-up and another division open")
    void aCompetitorWithAConfirmedSignUpAndAnotherDivisionOpen() {
        aCompetitorWithAProfileIsSignedIn();
        insertSignUpCompetition();
        mongoTemplate.updateFirst(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("_id")
                                .is(SIGN_UP_COMPETITION_ID)),
                new org.springframework.data.mongodb.core.query.Update()
                        .push(
                                "divisions",
                                Division.builder()
                                        .id(SIGN_UP_OTHER_DIVISION_ID)
                                        .discipline(Discipline.GI)
                                        .gender(Gender.FEMALE)
                                        .ageCategory(AgeCategory.ADULT)
                                        .belt(Belt.BLUE)
                                        .weightClass("-70 kg")
                                        .build()),
                Competition.class);
        Account competitor =
                mongoTemplate.findOne(new org.springframework.data.mongodb.core.query.Query(), Account.class);
        insertRegistration(competitor.getId(), RegistrationStatus.CONFIRMED);
    }

    @State("a competition with a confirmed competitor")
    void aCompetitionWithAConfirmedCompetitor() {
        insertSignUpCompetition();
        insertRegistration("0123456789abcdef0123dddd", RegistrationStatus.CONFIRMED);
    }

    @State("a finished competition with a recorded podium")
    void aFinishedCompetitionWithARecordedPodium() {
        String competitionId = "0123456789abcdef0123ffff";
        String divisionId = "0123456789abcdef01230001";
        String gold = "0123456789abcdef01230002";
        String silver = "0123456789abcdef01230003";
        mongoTemplate.insert(Competition.builder()
                .id(competitionId)
                .slug("pact-finished")
                .name("Pact Finished Competition")
                .date(LocalDate.parse("2026-06-27"))
                .venue(location())
                .entryFeeCents(2500)
                .registrationOpensAt(Instant.parse("2026-05-01T09:00:00Z"))
                .registrationClosesAt(Instant.parse("2026-06-20T20:00:00Z"))
                .status(CompetitionStatus.FINISHED)
                .version(0L)
                .divisions(List.of(Division.builder()
                        .id(divisionId)
                        .discipline(Discipline.GI)
                        .gender(Gender.FEMALE)
                        .ageCategory(AgeCategory.ADULT)
                        .belt(Belt.BLUE)
                        .weightClass("-64 kg")
                        .result(com.bjjeire.api.competition.DivisionResult.builder()
                                .goldRegistrationId(gold)
                                .silverRegistrationId(silver)
                                .confirmedCompetitors(2)
                                .recordedAt(FIXED_NOW)
                                .recordedBy("pact")
                                .build())
                        .build()))
                .build());
        insertMedallist(competitionId, divisionId, gold, "Aoife Byrne", "Team X", "Alliance");
        insertMedallist(competitionId, divisionId, silver, "Ciaran Byrne", "Team Y", "Checkmat");
    }

    private void insertMedallist(
            String competitionId,
            String divisionId,
            String registrationId,
            String name,
            String academy,
            String affiliation) {
        mongoTemplate.insert(CompetitionRegistration.builder()
                .id(registrationId)
                .competitionId(competitionId)
                .divisionId(divisionId)
                // One active sign-up per competitor and division: each medallist is a different competitor.
                .accountId("competitor-" + registrationId)
                .status(RegistrationStatus.CONFIRMED)
                .active(Boolean.TRUE)
                .displayName(name)
                .academy(new Academy(academy))
                .academyKey("name:" + academy.toLowerCase(java.util.Locale.ROOT))
                .affiliation(affiliation)
                .affiliationKey(affiliation.toLowerCase(java.util.Locale.ROOT))
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    private void insertSignUpCompetition() {
        mongoTemplate.insert(Competition.builder()
                .id(SIGN_UP_COMPETITION_ID)
                .slug("pact-sign-up")
                .name("Pact Sign-Up Competition")
                .date(LocalDate.parse("2026-06-27"))
                .venue(location())
                .entryFeeCents(2500)
                .registrationOpensAt(Instant.parse("2026-05-01T09:00:00Z"))
                .registrationClosesAt(Instant.parse("2026-06-20T20:00:00Z"))
                .status(CompetitionStatus.PUBLISHED)
                .version(0L)
                .divisions(List.of(Division.builder()
                        .id(SIGN_UP_DIVISION_ID)
                        .discipline(Discipline.GI)
                        .gender(Gender.FEMALE)
                        .ageCategory(AgeCategory.ADULT)
                        .belt(Belt.BLUE)
                        .weightClass("-64 kg")
                        .build()))
                .build());
    }

    private void insertRegistration(String accountId, RegistrationStatus status) {
        mongoTemplate.insert(CompetitionRegistration.builder()
                .id(SIGN_UP_REGISTRATION_ID)
                .competitionId(SIGN_UP_COMPETITION_ID)
                .divisionId(SIGN_UP_DIVISION_ID)
                .accountId(accountId)
                .status(status)
                .active(Boolean.TRUE)
                .holdExpiresAt(status == RegistrationStatus.AWAITING_PAYMENT ? FIXED_NOW.plusSeconds(1800) : null)
                .displayName("Aoife Byrne")
                .academy(new Academy("Team X"))
                .affiliation("Alliance")
                .payment(Payment.builder()
                        .checkoutSessionId("cs_test_pact")
                        .checkoutUrl("https://checkout.stripe.com/c/pay/cs_test_pact")
                        .amountCents(2500)
                        .currency("EUR")
                        .status(status == RegistrationStatus.CONFIRMED ? PaymentStatus.PAID : PaymentStatus.PENDING)
                        .paymentIntentId(status == RegistrationStatus.CONFIRMED ? "pi_test_pact" : null)
                        .build())
                .createdOnUtc(FIXED_NOW)
                .build());
    }

    @State("the organisation has staff")
    void theOrganisationHasStaff() {
        // Every test starts with one active login per role (MongoIntegrationTest).
    }

    @State("the organisation has a location")
    void theOrganisationHasALocation() {
        // Every test starts with the organisation and its bootstrap location, at version 0 (MongoIntegrationTest).
    }

    @State("the owner was mailed a sign-in link")
    void theOwnerWasMailedASignInLink() throws NoSuchAlgorithmException {
        // Only the token's hash is stored (specs/database-contracts/staff-link.md).
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(STAFF_LINK_TOKEN.getBytes(StandardCharsets.UTF_8));
        mongoTemplate.insert(StaffLink.builder()
                .purpose(StaffLinkPurpose.SIGN_IN)
                .staffLoginId(OWNER_LOGIN_ID)
                .tokenHash(HexFormat.of().formatHex(hash))
                .expiresAt(FIXED_NOW.plus(StaffLinkPurpose.SIGN_IN.lifetime()))
                .createdAt(FIXED_NOW)
                .build());
    }

    @State("the owner gave support access")
    void theOwnerGaveSupportAccess() {
        mongoTemplate.insert(SupportGrant.builder()
                .operatorEmail("operator@platform.test")
                .reason("Stripe setup")
                .grantedBy(OWNER_LOGIN_ID)
                .startsAt(FIXED_NOW)
                .endsAt(FIXED_NOW.plus(Duration.ofHours(2)))
                .createdAt(FIXED_NOW)
                .build());
    }

    @State("feature flags are configured")
    void featureFlagsAreConfigured() {
        // Flags come from configuration, not Mongo DB.
    }

    private static Location location() {
        return new Location(
                "1 Main Street",
                "Dublin Gym",
                new GeoCoordinates("Point", List.of(-6.2603, 53.3498), "Dublin", "test"));
    }
}
