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

    /** #5036: with the feature off, the directory reads as it always did. */
    @ParameterizedTest
    @Tag("#5036")
    @ValueSource(strings = {ApiRoutes.GYM, ApiRoutes.BJJ_EVENT, ApiRoutes.COMPETITION, ApiRoutes.STORE})
    void shouldServeDirectoryListsToAnonymousVisitors(String route) {
        assertThat(restTemplate.getForEntity(route, String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    /** Read-only mode still protects the directory, even from the admin. */
    @Test
    void shouldKeepAnsweringMethodNotAllowedForAdminDirectoryWrites() {
        ResponseEntity<String> response = exchange(HttpMethod.POST, ApiRoutes.GYM, "integration-test-token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody()).contains("urn:bjjeire:method-not-allowed");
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
