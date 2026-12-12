package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Who may call each kind of competition route (ADR-0012, ADR-0013, contracts/contract.yaml).
 *
 * <p>These assert the security rules only. A caller who is let through reaches the controller, or a 404 while the route
 * has no controller yet, so "allowed" means neither 401 nor 403.
 */
class CompetitionRouteAuthorizationIT extends MongoIntegrationTest {
    private static final String ID = "/0123456789abcdef01234567";

    @Test
    void shouldLetAnyoneReadPublicCompetitionRoutes() {
        for (String path : new String[] {
            ApiRoutes.COMPETITION,
            ApiRoutes.COMPETITION + "/bjjeire",
            ApiRoutes.COMPETITION + ID + "/competitor",
            ApiRoutes.COMPETITION + ID + "/leaderboard"
        }) {
            assertAllowed(status(HttpMethod.GET, path, null));
        }
    }

    @Test
    void shouldReserveCompetitionAdminReadsForTheAdmin() {
        for (String path :
                new String[] {ApiRoutes.COMPETITION + "/admin", ApiRoutes.COMPETITION + ID + "/registration"}) {
            assertThat(status(HttpMethod.GET, path, null)).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(status(HttpMethod.GET, path, ACCOUNT_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
            assertAllowed(status(HttpMethod.GET, path, OWNER_TOKEN));
        }
        // Spec 007 FR-001a: front desk may view sign-ups but not the organiser's competition list.
        assertThat(status(HttpMethod.GET, ApiRoutes.COMPETITION + "/admin", FRONT_DESK_TOKEN))
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldReserveCompetitionWritesForTheAdmin() {
        for (HttpMethod method : new HttpMethod[] {HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE}) {
            for (String path : new String[] {
                ApiRoutes.COMPETITION,
                ApiRoutes.COMPETITION + ID + "/publish",
                ApiRoutes.COMPETITION + ID + "/division" + ID + "/result",
                ApiRoutes.COMPETITION + ID + "/registration" + ID + "/cancel"
            }) {
                assertThat(status(method, path, null)).isEqualTo(HttpStatus.UNAUTHORIZED);
                assertThat(status(method, path, ACCOUNT_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
                assertAllowed(status(method, path, OWNER_TOKEN));
            }
        }
    }

    @Test
    void shouldReserveCompetitorRoutesForSignedInCompetitors() {
        record Call(HttpMethod method, String path) {}
        for (Call call : new Call[] {
            new Call(HttpMethod.GET, ApiRoutes.ACCOUNT + "/me"),
            new Call(HttpMethod.PUT, ApiRoutes.ACCOUNT + "/me"),
            new Call(HttpMethod.DELETE, ApiRoutes.ACCOUNT + "/me"),
            new Call(HttpMethod.GET, ApiRoutes.ACCOUNT + "/me/competitions"),
            new Call(HttpMethod.GET, ApiRoutes.REGISTRATION + "/me"),
            new Call(HttpMethod.POST, ApiRoutes.REGISTRATION),
            new Call(HttpMethod.POST, ApiRoutes.REGISTRATION + ID + "/cancel"),
            new Call(HttpMethod.PUT, ApiRoutes.REGISTRATION + ID + "/division"),
            new Call(HttpMethod.GET, ApiRoutes.COMPETITION + ID + "/eligible-division")
        }) {
            assertThat(status(call.method(), call.path(), null))
                    .as("anonymous %s %s", call.method(), call.path())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
            // The admin is not a competitor: the writer scope opens no competitor route.
            assertThat(status(call.method(), call.path(), OWNER_TOKEN))
                    .as("admin %s %s", call.method(), call.path())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(status(call.method(), call.path(), ACCOUNT_TOKEN_WITHOUT_SCOPE))
                    .as("account tenant without scope %s %s", call.method(), call.path())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            // A fresh competitor per call: DELETE /competitor/me really deletes the account it is sent with.
            assertAllowed(status(call.method(), call.path(), accountToken("route-" + call.method() + call.path())));
        }
    }

    /**
     * ADR-0012: a competitor is a principal from the account tenant. A Microsoft work token is not one, and since spec
     * 007 slice 5 its issuer is not trusted at all.
     */
    @Test
    void shouldNotTreatAWorkTokenAsACompetitor() {
        for (String path : new String[] {
            ApiRoutes.ACCOUNT + "/me", ApiRoutes.REGISTRATION + "/me", ApiRoutes.COMPETITION + ID + "/eligible-division"
        }) {
            assertThat(status(HttpMethod.GET, path, WORKFORCE_TOKEN)).as(path).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    /** Spring MVC serves HEAD through the GET handler, so the admin rule must not be GET-only. */
    @Test
    void shouldRefuseHeadOnAdminReadsToNonAdmins() {
        for (String path :
                new String[] {ApiRoutes.COMPETITION + "/admin", ApiRoutes.COMPETITION + ID + "/registration"}) {
            assertThat(status(HttpMethod.HEAD, path, null)).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(status(HttpMethod.HEAD, path, ACCOUNT_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(status(HttpMethod.HEAD, path, ACCOUNT_TOKEN_WITHOUT_SCOPE))
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertAllowed(status(HttpMethod.HEAD, path, OWNER_TOKEN));
        }
        assertThat(status(HttpMethod.HEAD, ApiRoutes.COMPETITION + "/admin", FRONT_DESK_TOKEN))
                .isEqualTo(HttpStatus.FORBIDDEN);
        String eligible = ApiRoutes.COMPETITION + ID + "/eligible-division";
        assertThat(status(HttpMethod.HEAD, eligible, null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(status(HttpMethod.HEAD, eligible, OWNER_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
    }

    /**
     * Everything not named in the security configuration is the owner's (spec 007 FR-001a). A self-registered
     * competitor and every other staff role are refused.
     */
    @Test
    void shouldNotLetCompetitorTokensSatisfyTheAuthenticatedFallback() {
        for (String path : new String[] {"/actuator/metrics", "/actuator/prometheus"}) {
            assertThat(status(HttpMethod.GET, path, null)).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(status(HttpMethod.GET, path, ACCOUNT_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(status(HttpMethod.GET, path, ACCOUNT_TOKEN_WITHOUT_SCOPE))
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(status(HttpMethod.GET, path, COACH_TOKEN)).isEqualTo(HttpStatus.FORBIDDEN);
            assertAllowed(status(HttpMethod.GET, path, OWNER_TOKEN));
        }
    }

    /** ADR-0013: Stripe presents no bearer token; the controller verifies its signature instead. */
    @Test
    void shouldLetTheStripeWebhookThroughWithoutABearerToken() {
        assertAllowed(status(HttpMethod.POST, ApiRoutes.STRIPE_WEBHOOK, null));
    }

    /** ADR-0014: outside local development there is no local sign-in, so nobody can obtain a token from the API. */
    @Test
    void shouldOfferNoLocalSignInOutsideLocalDevelopment() {
        for (String path : new String[] {ApiRoutes.LOCAL_SIGN_IN, ApiRoutes.LOCAL_ACCOUNT_SIGN_IN}) {
            var response = restTemplate.exchange(
                    path, HttpMethod.POST, jsonEntity("{ \"email\": \"a@example.test\" }", null), String.class);

            assertThat(response.getStatusCode()).as(path).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.NOT_FOUND);
            assertThat(response.getBody()).doesNotContain("accessToken");
        }
    }

    private HttpStatusCode status(HttpMethod method, String path, String bearerToken) {
        return restTemplate
                .exchange(path, method, jsonEntity("{}", bearerToken), String.class)
                .getStatusCode();
    }

    private static void assertAllowed(HttpStatusCode status) {
        assertThat(status).isNotIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }
}
