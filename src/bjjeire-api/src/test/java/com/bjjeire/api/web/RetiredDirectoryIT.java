package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The retired Irish directory's API routes answer 410 Gone for one release (spec 006, #9004). Read-only mode is covered
 * in {@code BjjEireCompetitionFeatureOffIT}, which runs with it on.
 */
class RetiredDirectoryIT extends MongoIntegrationTest {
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
    void shouldAnswerGoneOnEveryMethodWithOrWithoutAToken(String path) {
        for (String token : new String[] {null, "integration-test-token", ACCOUNT_TOKEN}) {
            for (HttpMethod method : METHODS) {
                ResponseEntity<String> response =
                        restTemplate.exchange(path, method, jsonEntity("{}", token), String.class);

                assertThat(response.getStatusCode())
                        .as("%s %s with token %s", method, path, token)
                        .isEqualTo(HttpStatus.GONE);
                assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
                JsonNode body = objectMapper.readTree(response.getBody());
                assertThat(body.at("/type").asString()).isEqualTo("urn:bjjeire:directory-closed");
                assertThat(body.at("/title").asString()).isEqualTo("The BJJ Éire directory has closed");
                assertThat(body.at("/status").asInt()).isEqualTo(410);
                assertThat(body.at("/detail").asString())
                        .isEqualTo("Gyms, events and stores are no longer listed. See /competitions and /shop.");
                assertThat(body.at("/instance").asString()).isEqualTo(path);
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
                        || path.startsWith("/api/v1/competition"));
    }
}
