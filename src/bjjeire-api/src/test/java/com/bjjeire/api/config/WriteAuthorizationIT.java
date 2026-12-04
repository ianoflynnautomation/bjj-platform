package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * The writer-only catch-all (constitution principle V), driven through creating a BJJ Éire competition: a write no
 * other rule names.
 */
class WriteAuthorizationIT extends MongoIntegrationTest {
    private static final String CREATE = ApiRoutes.BJJEIRE_COMPETITION;

    @Test
    void shouldRejectAnonymousCreateWithUnauthorized() {
        ResponseEntity<String> response = restTemplate.postForEntity(CREATE, jsonEntity("{}", null), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("urn:bjjeire:unauthorized");
    }

    @Test
    void shouldRejectMalformedBearerWithUnauthorized() {
        ResponseEntity<String> response =
                restTemplate.postForEntity(CREATE, jsonEntity("{}", "not a token"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("urn:bjjeire:unauthorized");
    }

    @Test
    void shouldRejectCreateWhenTokenLacksWriterScope() {
        ResponseEntity<String> response =
                restTemplate.postForEntity(CREATE, jsonEntity("{}", "reader-token-without-writer-scope"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).contains("urn:bjjeire:forbidden");
    }

    /** Past authorization: an empty command is refused by validation, not by security. */
    @Test
    void shouldLetAWriterTokenThroughToValidation() {
        ResponseEntity<String> response = restTemplate.postForEntity(CREATE, jsonEntity("{}"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("urn:bjjeire:validation-error");
    }

    /** #5037: a signed-in competitor has no power over the organiser's writes. */
    @Test
    @Tag("#5037")
    void shouldForbidOrganiserWritesForCompetitorTokens() {
        String id = "/0123456789abcdef01234567";
        for (String token : List.of(ACCOUNT_TOKEN, ACCOUNT_TOKEN_WITHOUT_SCOPE)) {
            HttpEntity<String> request = jsonEntity("{}", token);

            assertForbidden(restTemplate.exchange(CREATE, HttpMethod.POST, request, String.class));
            assertForbidden(restTemplate.exchange(CREATE + id, HttpMethod.PUT, request, String.class));
            assertForbidden(restTemplate.exchange(CREATE + id, HttpMethod.DELETE, request, String.class));
        }
    }

    private static void assertForbidden(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).contains("urn:bjjeire:forbidden");
    }
}
