package com.bjjeire.api.testsupport;

import com.bjjeire.api.access.AccessEvent;
import com.bjjeire.api.access.AccessSettings;
import com.bjjeire.api.account.Account;
import com.bjjeire.api.account.DeletedAccount;
import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendance.CheckInPoint;
import com.bjjeire.api.attendance.MemberCode;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.belt.BeltSystem;
import com.bjjeire.api.belt.CurriculumItem;
import com.bjjeire.api.belt.CurriculumSignOff;
import com.bjjeire.api.belt.MemberRank;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.belt.RankRequirement;
import com.bjjeire.api.billing.BillingSettings;
import com.bjjeire.api.billing.Discount;
import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.Refund;
import com.bjjeire.api.booking.Booking;
import com.bjjeire.api.booking.BookingRules;
import com.bjjeire.api.booking.PrivateSlot;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.feature.FeatureOffImpactRegistry;
import com.bjjeire.api.feature.FeatureSetting;
import com.bjjeire.api.forecast.Forecast;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.memberapp.MemberAppDelivery;
import com.bjjeire.api.memberapp.NotificationPreference;
import com.bjjeire.api.memberapp.PushSubscription;
import com.bjjeire.api.memberhealth.MemberHealth;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.metrics.MetricRollup;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStripeEvent;
import com.bjjeire.api.order.ShopSettings;
import com.bjjeire.api.organisation.OrganisationDataMove;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.pos.PosItem;
import com.bjjeire.api.pos.PosReader;
import com.bjjeire.api.pos.Sale;
import com.bjjeire.api.pos.TillDay;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductPhotoStore;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.registration.StripeEvent;
import com.bjjeire.api.report.ReportSchedule;
import com.bjjeire.api.staff.StaffCeremony;
import com.bjjeire.api.staff.StaffCredential;
import com.bjjeire.api.staff.StaffDirectory;
import com.bjjeire.api.staff.StaffLink;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.staff.StaffLoginState;
import com.bjjeire.api.staff.StaffSession;
import com.bjjeire.api.staff.SupportGrant;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.OrganisationEntitlements;
import com.mongodb.client.MongoClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Base class for MongoDB-backed integration tests.
 *
 * <p>A single container and a single Spring context are shared by every subclass: the container is started once per JVM
 * and the identical context configuration lets Spring's context cache reuse one application context for the whole
 * failsafe run.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ContextConfiguration(classes = MongoIntegrationTest.SharedOverrides.class)
public abstract class MongoIntegrationTest {

    protected static final Instant FIXED_NOW = Instant.parse("2026-05-31T00:00:00Z");

    /** The staff logins every test starts with (spec 007 slice 5). Each non-owner works at the bootstrap location. */
    protected static final String OWNER_LOGIN_ID = "5af000000000000000000001";

    protected static final String MANAGER_LOGIN_ID = "5af000000000000000000002";
    protected static final String COACH_LOGIN_ID = "5af000000000000000000003";
    protected static final String FRONT_DESK_LOGIN_ID = "5af000000000000000000004";

    /** Real staff tokens for those logins, signed with the test key and valid at {@link #FIXED_NOW}. */
    protected static final String OWNER_TOKEN = StaffTestTokens.sign(OWNER_LOGIN_ID, "OWNER", FIXED_NOW);

    protected static final String MANAGER_TOKEN = StaffTestTokens.sign(MANAGER_LOGIN_ID, "MANAGER", FIXED_NOW);
    protected static final String COACH_TOKEN = StaffTestTokens.sign(COACH_LOGIN_ID, "COACH", FIXED_NOW);
    protected static final String FRONT_DESK_TOKEN = StaffTestTokens.sign(FRONT_DESK_LOGIN_ID, "FRONT_DESK", FIXED_NOW);

    /** Who an owner-token write is recorded as: the owner's login id, the token's subject. */
    protected static final String AUTHENTICATED_USER = OWNER_LOGIN_ID;

    /**
     * A Microsoft work token, as the admin used before spec 007 slice 5. Its issuer is no longer trusted: every route
     * that needs a token answers 401 to it.
     */
    protected static final String WORKFORCE_TOKEN = StaffTestTokens.sign(
            "workforce-user", "OWNER", FIXED_NOW, "https://login.microsoftonline.com/test/v2.0", "api://test", null);

    /** A bearer value the stub decoder turns into a signed-in competitor (ADR-0012). */
    protected static final String ACCOUNT_TOKEN = "competitor-token";

    /** An account tenant token that lacks the account scope. */
    protected static final String ACCOUNT_TOKEN_WITHOUT_SCOPE = "competitor-noscope-token";

    protected static final String ACCOUNT_SUBJECT = "competitor-integration-test";

    /**
     * Prefix of a bearer value naming its own competitor: {@code accountToken("b")} is a competitor whose subject is
     * {@code b}, so a test can sign in as two different people.
     */
    protected static final String ACCOUNT_TOKEN_AS = "competitor-token-as-";

    protected static final String ACCOUNT_SCOPE = "access_as_account";

    /** A scope a competitor's token names that sounds like a staff right. It must never become one (#9133). */
    private static final String STAFF_LIKE_SCOPE = "access_as_writer";
    // Must match bjj-platform.account-auth.issuer-uri in src/test/resources/application.yml.
    protected static final String ACCOUNT_ISSUER =
            "https://11111111-1111-1111-1111-111111111111.ciamlogin.com/" + "11111111-1111-1111-1111-111111111111/v2.0";

    @Autowired
    protected MongoTemplate mongoTemplate;

    @Autowired
    protected ApiCache apiCache;

    @Autowired
    protected RecordingIdentityDirectory identityDirectory;

    @Autowired
    protected RecordingPaymentGateway paymentGateway;

    @Autowired
    protected RecordingShopPaymentGateway shopPaymentGateway;

    @Autowired
    protected RecordingMailer mailer;

    @Autowired
    protected RecordingPushTransport pushTransport;

    @Autowired
    protected RecordingAthleteOrganisationIndex athleteOrganisations;

    @Autowired
    protected RecordingStripeConnectGateway connectGateway;

    @Autowired
    protected RecordingPaymentProcessor paymentProcessor;

    @Autowired
    private MongoClient mongoClient;

    @Autowired
    private OrganisationDataMove organisationDataMove;

    @Autowired
    private StaffDirectory staffDirectory;

    @Autowired
    protected FeatureFlagService featureFlags;

    @Autowired
    protected OrganisationEntitlements entitlements;

    @Autowired
    protected FeatureOffImpactRegistry featureOffImpacts;

    @LocalServerPort
    private int port;

    protected RestTemplate restTemplate;

    @BeforeEach
    void configureRestTemplate() {
        RestTemplate template = new RestTemplate();
        // HttpURLConnection hides a 401 body once WWW-Authenticate is set.
        template.setRequestFactory(new JdkClientHttpRequestFactory());
        template.setUriTemplateHandler(new DefaultUriBuilderFactory("http://localhost:" + port));
        template.setErrorHandler(response -> false);
        this.restTemplate = template;
    }

    @BeforeEach
    void resetPersistentState() {
        disableTtlMonitorOnce();
        for (Class<?> entityType : List.of(
                Competition.class,
                Account.class,
                DeletedAccount.class,
                CompetitionRegistration.class,
                StripeEvent.class,
                Product.class,
                MerchOrder.class,
                OrderStripeEvent.class,
                ShopSettings.class,
                AuditLogEntry.class,
                OrganisationSettings.class,
                OrganisationLocation.class,
                StaffLogin.class,
                StaffCredential.class,
                StaffLink.class,
                StaffSession.class,
                StaffCeremony.class,
                SupportGrant.class,
                FeatureSetting.class,
                Member.class,
                Payer.class,
                MembershipPlan.class,
                Membership.class,
                Payment.class,
                Invoice.class,
                Refund.class,
                Discount.class,
                BillingSettings.class,
                TimetableClass.class,
                ClassSession.class,
                Attendance.class,
                CheckInPoint.class,
                AccessEvent.class,
                MemberCode.class,
                AccessSettings.class,
                BeltSystem.class,
                RankRequirement.class,
                CurriculumItem.class,
                MemberRank.class,
                Promotion.class,
                CurriculumSignOff.class,
                MetricRollup.class,
                Booking.class,
                BookingRules.class,
                PrivateSlot.class,
                Sale.class,
                TillDay.class,
                PosItem.class,
                PosReader.class,
                ReportSchedule.class,
                Forecast.class,
                MemberHealth.class,
                PushSubscription.class,
                NotificationPreference.class,
                MemberAppDelivery.class)) {
            mongoTemplate.remove(new Query(), entityType);
        }
        for (String suffix : List.of(".files", ".chunks")) {
            mongoTemplate.getCollection(ProductPhotoStore.BUCKET + suffix).deleteMany(new org.bson.Document());
        }
        for (String tag : List.of(ApiCache.COMPETITIONS_TAG, ApiCache.MERCH_TAG, ApiCache.GYM_TAG)) {
            apiCache.removeByTag(tag);
        }
        // ShedLock's collection. Feature code never reads it. A lock left by one test must not skip the next sweep.
        mongoTemplate.dropCollection("shedLock");
        featureFlags.evict();
        entitlements.reset();
        featureOffImpacts.clearExtras();
        organisationDataMove.ensureBootstrap();
        seedStaff();
        identityDirectory.reset();
        paymentGateway.reset();
        shopPaymentGateway.reset();
        connectGateway.reset();
        paymentProcessor.reset();
        mailer.reset();
        pushTransport.reset();
        athleteOrganisations.reset();
    }

    /**
     * The four staff logins behind the shared tokens. The directory cache is emptied so no earlier test's state leaks.
     */
    private void seedStaff() {
        staffDirectory.clear();
        insertStaff(OWNER_LOGIN_ID, "owner@example.test", "Olive Owner", StaffRole.OWNER, List.of());
        insertStaff(
                MANAGER_LOGIN_ID,
                "manager@example.test",
                "Mary Manager",
                StaffRole.MANAGER,
                List.of(OrganisationIds.BOOTSTRAP_LOCATION));
        insertStaff(
                COACH_LOGIN_ID,
                "coach@example.test",
                "Colm Coach",
                StaffRole.COACH,
                List.of(OrganisationIds.BOOTSTRAP_LOCATION));
        insertStaff(
                FRONT_DESK_LOGIN_ID,
                "desk@example.test",
                "Fiona Desk",
                StaffRole.FRONT_DESK,
                List.of(OrganisationIds.BOOTSTRAP_LOCATION));
    }

    /** Inserts an active staff login with a fixed id. */
    protected StaffLogin insertStaff(
            String id, String email, String displayName, StaffRole role, List<String> locationIds) {
        return mongoTemplate.insert(StaffLogin.builder()
                .id(id)
                .email(email)
                .displayName(displayName)
                .role(role)
                .locationIds(locationIds)
                .state(StaffLoginState.ACTIVE)
                .securityVersion(0L)
                .ownerGuard(0L)
                .version(0L)
                .createdAt(FIXED_NOW)
                .createdBy(StaffLogin.BOOTSTRAP)
                .build());
    }

    /** A staff token for any login id, valid at {@link #FIXED_NOW}. */
    protected static String staffToken(String loginId, StaffRole role) {
        return StaffTestTokens.sign(loginId, role.name(), FIXED_NOW);
    }

    private static volatile boolean ttlMonitorDisabled;

    /**
     * Stops the server's TTL monitor. Test documents stamp {@code expiresAt} and {@code retainUntil} from
     * {@link #FIXED_NOW}, which is in the real past, so the monitor (it wakes every 60 seconds) would delete them in
     * the middle of whichever test it lands on. The TTL indexes are still created and asserted.
     */
    private void disableTtlMonitorOnce() {
        if (ttlMonitorDisabled) {
            return;
        }
        mongoClient
                .getDatabase("admin")
                .runCommand(new org.bson.Document("setParameter", 1).append("ttlMonitorEnabled", false));
        ttlMonitorDisabled = true;
    }

    /** An account token for the competitor whose subject is {@code subject}. It carries no {@code iat}. */
    protected static String accountToken(String subject) {
        return ACCOUNT_TOKEN_AS + subject;
    }

    /** An account token for {@code subject} issued at {@code issuedAt}: a later sign-in of the same person. */
    protected static String accountToken(String subject, Instant issuedAt) {
        return ACCOUNT_TOKEN_AS + subject + ISSUED_AT_MARKER + issuedAt.getEpochSecond();
    }

    private static final String ISSUED_AT_MARKER = "~iat~";
    private static final String EMAIL_MARKER = "~email~";

    /**
     * An account token for {@code subject} whose {@code email} claim is {@code email} exactly as given, spaces and
     * letter case included; with a null {@code email} the token carries no email claim (research R3).
     */
    protected static String accountTokenWithEmail(String subject, String email) {
        String encoded = email == null
                ? ""
                : java.util.Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(email.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return ACCOUNT_TOKEN_AS + subject + EMAIL_MARKER + encoded;
    }

    /** The email claim a stub account token carries: the one it names, none, or by default its subject's. */
    private static String emailClaim(String token, String subject) {
        int marker = token.indexOf(EMAIL_MARKER);
        if (marker < 0) {
            return accountEmail(subject);
        }
        String encoded = token.substring(marker + EMAIL_MARKER.length());
        return encoded.isEmpty()
                ? null
                : new String(java.util.Base64.getUrlDecoder().decode(encoded), java.nio.charset.StandardCharsets.UTF_8);
    }

    /** The email the stub decoder puts in an account token. */
    protected static String accountEmail(String subject) {
        return subject + "@example.test";
    }

    /** The directory object id the stub decoder puts in an account token. */
    protected static String accountObjectId(String subject) {
        return "oid-" + subject;
    }

    /** A JSON body sent as the owner. */
    protected static HttpEntity<String> jsonEntity(String body) {
        return jsonEntity(body, OWNER_TOKEN);
    }

    protected static HttpEntity<String> jsonEntity(String body, String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        if (bearerToken != null) {
            headers.setBearerAuth(bearerToken);
        }
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    @TestConfiguration
    public static class SharedOverrides {
        @Bean
        @ServiceConnection
        MongoDBContainer mongoDbContainer() {
            // A single-node replica set, as every environment runs: the event publication registry writes in a
            // transaction (ADR-0017), and a standalone server refuses transactions.
            return new MongoDBContainer("mongo:8.2").withReplicaSet();
        }

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }

        @Bean
        @Primary
        RecordingIdentityDirectory recordingIdentityDirectory() {
            return new RecordingIdentityDirectory();
        }

        @Bean
        @Primary
        RecordingPaymentGateway recordingPaymentGateway() {
            return new RecordingPaymentGateway();
        }

        @Bean
        @Primary
        RecordingShopPaymentGateway recordingShopPaymentGateway() {
            return new RecordingShopPaymentGateway();
        }

        @Bean
        @Primary
        RecordingStripeConnectGateway recordingStripeConnectGateway() {
            return new RecordingStripeConnectGateway();
        }

        @Bean
        @Primary
        RecordingPaymentProcessor recordingPaymentProcessor() {
            return new RecordingPaymentProcessor();
        }

        @Bean
        @Primary
        RecordingMailer recordingMailer() {
            return new RecordingMailer();
        }

        @Bean
        @Primary
        RecordingPushTransport recordingPushTransport() {
            return new RecordingPushTransport();
        }

        @Bean
        @Primary
        RecordingAthleteOrganisationIndex recordingAthleteOrganisationIndex() {
            return new RecordingAthleteOrganisationIndex();
        }

        /**
         * The fallback decoder (SecurityConfig): it sees only tokens no trusted issuer claims. A "competitor" value
         * becomes a token from the account tenant, which carries a scope claim naming a staff-sounding scope as well,
         * which must never become an authority (#9133). Anything else is refused, as in production: staff tokens are
         * real and go to the staff issuer, and a Microsoft work token is not trusted (spec 007 slice 5).
         */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                if (!token.contains("competitor")) {
                    throw new BadJwtException("This token's issuer is not trusted here.");
                }
                String scope = token.contains("noscope") ? STAFF_LIKE_SCOPE : STAFF_LIKE_SCOPE + " " + ACCOUNT_SCOPE;
                String subject;
                Instant issuedAt = null;
                if (token.startsWith(ACCOUNT_TOKEN_AS)) {
                    subject = token.substring(ACCOUNT_TOKEN_AS.length()).split(EMAIL_MARKER, 2)[0];
                    int marker = subject.indexOf(ISSUED_AT_MARKER);
                    if (marker >= 0) {
                        issuedAt = Instant.ofEpochSecond(
                                Long.parseLong(subject.substring(marker + ISSUED_AT_MARKER.length())));
                        subject = subject.substring(0, marker);
                    }
                } else {
                    subject = token.contains("noscope") ? ACCOUNT_SUBJECT + "-noscope" : ACCOUNT_SUBJECT;
                }
                Instant tokenIssuedAt = issuedAt;
                String tokenEmail = emailClaim(token, subject);
                return Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .claim("sub", subject)
                        .claims(claims -> {
                            if (tokenEmail != null) {
                                claims.put("email", tokenEmail);
                            }
                            if (tokenIssuedAt != null) {
                                claims.put("iat", tokenIssuedAt);
                            }
                        })
                        .claim("oid", accountObjectId(subject))
                        .claim("iss", ACCOUNT_ISSUER)
                        .claim("scope", scope)
                        .claim("roles", List.of("OWNER", "STAFF_OWNER"))
                        .build();
            };
        }
    }
}
