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
 * The retired Irish directory's API routes are gone (spec 006, #9004, tasks.md T055): after answering 410 for one
 * release they answer as any address that never existed, so `/api/v1/competition` is free for sub-record 007.
 */
class RetiredDirectoryIT extends MongoIntegrationTest {
    private static final String NEVER_EXISTED = "/api/v1/no-such-route";
    private static final HttpMethod[] METHODS = {
        HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE
    };

    @Autowired
    private ObjectMapper objectMapper;

    @ParameterizedTest
    @Tag("#9004")
    @ValueSource(
            strings = {
                "/api/v1/gym",
                "/api/v1/gym/665f1c2b9b1e8a0012345678",
                "/api/v1/bjjevent",
                "/api/v1/bjjevent/665f1c2b9b1e8a0012345678",
                "/api/v1/store",
                "/api/v1/store/665f1c2b9b1e8a0012345678",
                "/api/v1/competition",
                "/api/v1/competition/some-slug/more"
            })
    void shouldAnswerLikeAnAddressThatNeverExisted(String path) {
        for (String token : new String[] {null, "integration-test-token", ACCOUNT_TOKEN}) {
            for (HttpMethod method : METHODS) {
                ResponseEntity<String> retired =
                        restTemplate.exchange(path, method, jsonEntity("{}", token), String.class);
                ResponseEntity<String> unknown =
                        restTemplate.exchange(NEVER_EXISTED, method, jsonEntity("{}", token), String.class);

                assertThat(retired.getStatusCode())
                        .as("%s %s with token %s", method, path, token)
                        .isEqualTo(unknown.getStatusCode());
                assertThat(problemType(retired))
                        .as("%s %s with token %s", method, path, token)
                        .isEqualTo(problemType(unknown))
                        .isNotEqualTo("urn:bjjeire:directory-closed");
            }
        }
    }

    @Test
    @Tag("#9004")
    void shouldLeaveTheRetiredRoutesOutOfThePublishedContract() {
        JsonNode paths = objectMapper
                .readTree(
                        restTemplate.getForEntity("/v3/api-docs", String.class).getBody())
                .at("/paths");

        assertThat(paths.propertyNames())
                .noneMatch(path -> path.startsWith("/api/v1/gym")
                        || path.startsWith("/api/v1/bjjevent")
                        || path.startsWith("/api/v1/store")
                        || path.startsWith("/api/v1/competition/")
                        || path.equals("/api/v1/competition"));
    }

    private String problemType(ResponseEntity<String> response) {
        String body = response.getBody();
        return body == null || body.isBlank()
                ? ""
                : objectMapper.readTree(body).at("/type").asString();
    }
}
