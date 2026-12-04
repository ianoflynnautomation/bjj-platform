package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The competition feature's old address is removed in the release that renames it (spec 007, #9161, FR-029): it answers
 * exactly as an address that never existed, and is not kept as a second name for {@code /api/v1/competition}.
 */
class RetiredCompetitionRouteIT extends MongoIntegrationTest {
    private static final String NEVER_EXISTED = "/api/v1/no-such-route";
    private static final String OLD_PREFIX = "/api/v1/bjjeire-competition";
    private static final HttpMethod[] METHODS = {
        HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE
    };

    @Autowired
    private ObjectMapper objectMapper;

    @ParameterizedTest
    @Tag("#9161")
    @ValueSource(
            strings = {
                OLD_PREFIX,
                OLD_PREFIX + "/some-slug",
                OLD_PREFIX + "/admin",
                OLD_PREFIX + "/academies",
                OLD_PREFIX + "/665f1c2b9b1e8a0012345678/registration",
                OLD_PREFIX + "/665f1c2b9b1e8a0012345678/eligible-division"
            })
    void shouldAnswerTheOldCompetitionAddressLikeOneThatNeverExisted(String path) {
        for (String token : new String[] {null, "integration-test-token", ACCOUNT_TOKEN}) {
            for (HttpMethod method : METHODS) {
                ResponseEntity<String> old = restTemplate.exchange(path, method, jsonEntity("{}", token), String.class);
                ResponseEntity<String> unknown =
                        restTemplate.exchange(NEVER_EXISTED, method, jsonEntity("{}", token), String.class);

                assertThat(old.getStatusCode())
                        .as("%s %s with token %s", method, path, token)
                        .isEqualTo(unknown.getStatusCode());
                assertThat(problemType(old))
                        .as("%s %s with token %s", method, path, token)
                        .isEqualTo(problemType(unknown));
            }
        }
    }

    @Test
    @Tag("#9161")
    void shouldPublishOnlyTheNewCompetitionAddress() {
        JsonNode paths = objectMapper
                .readTree(
                        restTemplate.getForEntity("/v3/api-docs", String.class).getBody())
                .at("/paths");

        assertThat(paths.propertyNames()).noneMatch(path -> path.startsWith(OLD_PREFIX));
        assertThat(paths.propertyNames()).contains("/api/v1/competition", "/api/v1/competition/{slug}");
    }

    private String problemType(ResponseEntity<String> response) {
        String body = response.getBody();
        return body == null || body.isBlank()
                ? ""
                : objectMapper.readTree(body).at("/type").asString();
    }
}
