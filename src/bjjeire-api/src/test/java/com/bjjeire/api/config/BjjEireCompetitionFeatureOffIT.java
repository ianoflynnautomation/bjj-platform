package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

/**
 * #5038 in the assembled application: the competition feature switched off, read-only mode on, as production runs until
 * the feature is released.
 *
 * <p>This class costs a second application context. The shared context keeps the flag on for every other IT.
 */
// Same properties as MerchFeatureOffIT, so the two share one cached context.
@TestPropertySource(
        properties = {
            "bjjeire.feature-flags.BjjEireCompetitions=false",
            "bjjeire.feature-flags.Merch=false",
            "bjjeire.read-only-mode.enabled=true"
        })
class BjjEireCompetitionFeatureOffIT extends MongoIntegrationTest {
    private static final String ID = "/0123456789abcdef01234567";

    @ParameterizedTest
    @Tag("#5038")
    @ValueSource(
            strings = {
                ApiRoutes.BJJEIRE_COMPETITION,
                ApiRoutes.BJJEIRE_COMPETITION + "/bjjeire",
                ApiRoutes.BJJEIRE_COMPETITION + "/admin",
                ApiRoutes.BJJEIRE_COMPETITION + ID + "/leaderboard",
                ApiRoutes.BJJEIRE_COMPETITION + ID + "/eligible-division",
                ApiRoutes.REGISTRATION + "/me",
                "/api/v1/%62jjeire-competition"
            })
    void shouldAnswerNotFoundBeforeAuthenticationOnEveryBjjEireCompetitionRead(String path) {
        for (String token : new String[] {null, ACCOUNT_TOKEN, "integration-test-token"}) {
            assertFeatureAbsent(exchange(HttpMethod.GET, path, token));
        }
    }

    @ParameterizedTest
    @Tag("#5038")
    @ValueSource(
            strings = {
                ApiRoutes.BJJEIRE_COMPETITION,
                ApiRoutes.BJJEIRE_COMPETITION + ID + "/publish",
                ApiRoutes.REGISTRATION,
                ApiRoutes.STRIPE_WEBHOOK
            })
    void shouldAnswerNotFoundBeforeAuthenticationOnEveryBjjEireCompetitionWrite(String path) {
        for (String token : new String[] {null, ACCOUNT_TOKEN, "integration-test-token"}) {
            assertFeatureAbsent(exchange(HttpMethod.POST, path, token));
        }
    }

    /** #9013: academy suggestions are part of the BJJ Éire competitions feature. */
    @Test
    @Tag("#9013")
    void shouldAnswerNotFoundForAcademySuggestionsWhenTheFeatureIsOff() {
        assertFeatureAbsent(exchange(HttpMethod.GET, ApiRoutes.BJJEIRE_COMPETITION + "/academies?q=gym", null));
    }

    /** #9004, T055: the retired directory routes are gone; read-only mode treats their writes as any other write. */
    @ParameterizedTest
    @Tag("#9004")
    @ValueSource(strings = {"/api/v1/gym", "/api/v1/bjjevent/x", "/api/v1/store", "/api/v1/competition/x"})
    void shouldTreatRetiredDirectoryWritesLikeAnyUnknownWriteInReadOnlyMode(String path) {
        for (String token : new String[] {null, "integration-test-token"}) {
            ResponseEntity<String> retired = exchange(HttpMethod.POST, path, token);
            ResponseEntity<String> unknown = exchange(HttpMethod.POST, "/api/v1/no-such-route", token);

            assertThat(retired.getStatusCode()).isEqualTo(unknown.getStatusCode());
            assertThat(retired.getBody()).doesNotContain("urn:bjjeire:directory-closed");
        }
    }

    /** The feature flag endpoint tells the SPA the feature is off. */
    @Test
    @Tag("#5038")
    void shouldReportBjjEireCompetitionsOffToTheSpa() {
        assertThat(restTemplate
                        .getForEntity(ApiRoutes.FEATURE_FLAG, String.class)
                        .getBody())
                .contains("\"BjjEireCompetitions\":false");
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String bearerToken) {
        // A URI object keeps the percent-encoding exactly as written.
        return restTemplate.exchange(
                java.net.URI.create(restTemplate
                                .getUriTemplateHandler()
                                .expand("/")
                                .toString()
                                .replaceAll("/$", "")
                        + path),
                method,
                jsonEntity("{}", bearerToken),
                String.class);
    }

    /** #7001: with both features that use accounts off, the account is absent too, before any token is read. */
    @ParameterizedTest
    @Tag("#7001")
    @ValueSource(
            strings = {
                ApiRoutes.ACCOUNT + "/me",
                ApiRoutes.ACCOUNT + "/me/competitions",
                ApiRoutes.ACCOUNT + "/admin",
                "/api/v1/%61ccount/me"
            })
    void shouldAnswerNotFoundBeforeAuthenticationOnEveryAccountRouteWhileBothFeaturesAreOff(String path) {
        for (String token : new String[] {null, ACCOUNT_TOKEN, "integration-test-token"}) {
            for (HttpMethod method : new HttpMethod[] {HttpMethod.GET, HttpMethod.PUT, HttpMethod.DELETE}) {
                ResponseEntity<String> response = exchange(method, path, token);
                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                assertThat(response.getBody()).contains("BJJ Éire accounts are not available.");
            }
        }
    }

    private static void assertFeatureAbsent(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody())
                .contains("The BJJ Éire competitions feature is not available.")
                // Top level, as every other problem document has it, not nested under "properties".
                .containsPattern("^\\{.*\"traceId\":\"[^\"]+\"")
                .doesNotContain("\"properties\"");
    }
}
