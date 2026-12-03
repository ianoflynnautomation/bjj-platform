package com.bjjeire.api.account;

import static com.bjjeire.api.account.AccountTestData.profileJson;
import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** A profile is private to its owner: no other competitor, visitor or organiser route reaches it (#5009, FR-011). */
class AccountPrivacyIT extends MongoIntegrationTest {
    private static final String ME = ApiRoutes.ACCOUNT + "/me";
    private static final String AOIFE = accountToken("aoife");
    private static final String BRIAN = accountToken("brian");

    @Autowired
    @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping handlerMapping;

    @Test
    @Tag("#5009")
    void shouldNeverShowOneCompetitorAnotherCompetitorsProfile() {
        put(profileJson("Aoife"), AOIFE);

        // Brian sees his own, still unsaved profile, never Aoife's.
        assertThat(exchange(HttpMethod.GET, null, BRIAN).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange(HttpMethod.GET, null, BRIAN).getBody())
                .contains("\"saved\":false")
                .doesNotContain("Aoife")
                .doesNotContain(accountEmail("aoife"));
    }

    @Test
    @Tag("#5009")
    void shouldNeverLetOneCompetitorChangeOrDeleteAnotherCompetitorsProfile() {
        put(profileJson("Aoife"), AOIFE);

        put(profileJson("Brian"), BRIAN);
        exchange(HttpMethod.DELETE, null, BRIAN);

        assertThat(exchange(HttpMethod.GET, null, AOIFE).getBody()).contains("\"firstName\":\"Aoife\"");
        assertThat(mongoTemplate.findAll(Account.class))
                .extracting(Account::getSubject)
                .containsExactly("aoife");
    }

    @Test
    @Tag("#5009")
    void shouldRefuseVisitorsAndTheOrganiser() {
        put(profileJson("Aoife"), AOIFE);

        for (HttpMethod method : new HttpMethod[] {HttpMethod.GET, HttpMethod.PUT, HttpMethod.DELETE}) {
            assertThat(exchange(method, profileJson("Visitor"), null).getStatusCode())
                    .as("anonymous %s", method)
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(exchange(method, profileJson("Organiser"), "integration-test-token")
                            .getStatusCode())
                    .as("organiser %s", method)
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(restTemplate
                        .exchange(ME + "/competitions", HttpMethod.GET, jsonEntity(null, null), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(mongoTemplate.findAll(Account.class))
                .singleElement()
                .extracting(Account::getFirstName)
                .isEqualTo("Aoife");
    }

    @Test
    @Tag("#5009")
    void shouldOfferNoRouteThatNamesACompetitor() {
        java.util.List<String> accountRoutes = handlerMapping.getHandlerMethods().keySet().stream()
                .map(RequestMappingInfo::getPatternValues)
                .flatMap(java.util.Set::stream)
                .filter(pattern -> pattern.startsWith(ApiRoutes.ACCOUNT))
                .distinct()
                .toList();
        String admin = ApiRoutes.ACCOUNT + "/admin";
        // The holder's routes: the account's orders take an order id, never an account id (#7010).
        assertThat(accountRoutes.stream().filter(pattern -> !pattern.startsWith(admin)))
                .containsExactlyInAnyOrder(
                        ME,
                        ME + "/competitions",
                        ME + "/export",
                        ApiRoutes.ACCOUNT_ORDERS,
                        ApiRoutes.ACCOUNT_ORDERS + "/{id}",
                        ApiRoutes.ACCOUNT_ORDERS + "/{id}/checkout");
        // The only route that takes an account id is the organiser's deletion, behind the writer scope (#7031, #7032).
        assertThat(accountRoutes.stream().filter(pattern -> pattern.startsWith(admin)))
                .containsExactlyInAnyOrder(admin, admin + "/{id}");
    }

    private void put(String body, String token) {
        assertThat(exchange(HttpMethod.PUT, body, token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private org.springframework.http.ResponseEntity<String> exchange(HttpMethod method, String body, String token) {
        return restTemplate.exchange(ME, method, jsonEntity(body, token), String.class);
    }
}
