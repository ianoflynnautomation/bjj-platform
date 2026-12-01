package com.bjjeire.api.testsupport;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.account.DeletedAccount;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.deactivation.DeactivationLock;
import com.bjjeire.api.event.BjjEvent;
import com.bjjeire.api.gym.Gym;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStripeEvent;
import com.bjjeire.api.order.ShopSettings;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductPhotoStore;
import com.bjjeire.api.registration.BjjEireCompetitionRegistration;
import com.bjjeire.api.registration.StripeEvent;
import com.bjjeire.api.store.Store;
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
    protected static final String AUTHENTICATED_USER = "integration-test";
    protected static final String WRITER_SCOPE = "access_as_writer";

    /** A bearer value the stub decoder turns into a signed-in competitor (ADR-0012). */
    protected static final String ACCOUNT_TOKEN = "competitor-token";

    /** An account tenant token that lacks the account scope. */
    protected static final String ACCOUNT_TOKEN_WITHOUT_SCOPE = "competitor-noscope-token";

    /** A workforce token without the writer scope. */
    protected static final String READER_TOKEN = "reader-token-without-writer-scope";

    /** A workforce token whose roles claim contains an app role named ACCOUNT. */
    protected static final String WORKFORCE_TOKEN_WITH_ACCOUNT_APP_ROLE = "reader-token-with-approle";

    protected static final String ACCOUNT_SUBJECT = "competitor-integration-test";

    /**
     * Prefix of a bearer value naming its own competitor: {@code accountToken("b")} is a competitor whose subject is
     * {@code b}, so a test can sign in as two different people.
     */
    protected static final String ACCOUNT_TOKEN_AS = "competitor-token-as-";

    protected static final String ACCOUNT_SCOPE = "access_as_account";
    // Must match bjjeire.account-auth.issuer-uri in src/test/resources/application.yml.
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
    private MongoClient mongoClient;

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
                Gym.class,
                BjjEvent.class,
                Competition.class,
                Store.class,
                BjjEireCompetition.class,
                Account.class,
                DeletedAccount.class,
                BjjEireCompetitionRegistration.class,
                StripeEvent.class,
                Product.class,
                MerchOrder.class,
                OrderStripeEvent.class,
                ShopSettings.class,
                DeactivationLock.class,
                AuditLogEntry.class)) {
            mongoTemplate.remove(new Query(), entityType);
        }
        for (String suffix : List.of(".files", ".chunks")) {
            mongoTemplate.getCollection(ProductPhotoStore.BUCKET + suffix).deleteMany(new org.bson.Document());
        }
        for (String tag : List.of(
                ApiCache.GYMS_TAG,
                ApiCache.BJJ_EVENTS_TAG,
                ApiCache.COMPETITIONS_TAG,
                ApiCache.STORES_TAG,
                ApiCache.BJJEIRE_COMPETITIONS_TAG,
                ApiCache.MERCH_TAG)) {
            apiCache.removeByTag(tag);
        }
        identityDirectory.reset();
        paymentGateway.reset();
        shopPaymentGateway.reset();
        mailer.reset();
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

    protected static HttpEntity<String> jsonEntity(String body) {
        return jsonEntity(body, "integration-test-token");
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

        // Stub decoder: every token authenticates as the same user and, unless the token value
        // contains "reader", carries the writer scope so existing write ITs keep passing. A
        // "reader" token lets negative security tests assert 403 on writes. A "competitor" token is
        // issued by the account tenant; it carries a scope claim naming the writer scope as well,
        // which must never become an authority.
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
        RecordingMailer recordingMailer() {
            return new RecordingMailer();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                if (token.contains("competitor")) {
                    String scope = token.contains("noscope") ? WRITER_SCOPE : WRITER_SCOPE + " " + ACCOUNT_SCOPE;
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
                            .build();
                }
                Jwt.Builder builder =
                        Jwt.withTokenValue(token).header("alg", "none").claim("sub", AUTHENTICATED_USER);
                if (token.contains("approle")) {
                    builder.claim("roles", List.of("COMPETITOR"));
                }
                if (!token.contains("reader")) {
                    builder.claim("scope", WRITER_SCOPE);
                }
                return builder.build();
            };
        }
    }
}
