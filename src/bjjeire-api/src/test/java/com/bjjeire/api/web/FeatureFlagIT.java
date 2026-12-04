package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The published switch list after the Irish directory was retired (spec 006, #9011). */
class FeatureFlagIT extends MongoIntegrationTest {
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9011")
    void shouldListOnlyTheBjjEireCompetitionsAndMerchSwitches() {
        ResponseEntity<String> response = restTemplate.getForEntity(ApiRoutes.FEATURE_FLAG, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode flags = objectMapper.readTree(response.getBody());
        assertThat(flags.propertyNames()).containsExactlyInAnyOrder("BjjEireCompetitions", "Merch");
        // The shared test context switches both on (src/test/resources/application.yml).
        assertThat(flags.at("/BjjEireCompetitions").asBoolean()).isTrue();
        assertThat(flags.at("/Merch").asBoolean()).isTrue();
    }
}
