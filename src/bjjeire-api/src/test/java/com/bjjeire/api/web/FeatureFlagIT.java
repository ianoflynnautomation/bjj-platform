package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The published switch list: the directory's retired (spec 006, #9011), competitions named for the module (#9162). */
class FeatureFlagIT extends MongoIntegrationTest {
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9011")
    void shouldServeCompetitionsAndMerchAndLeaveOrganisationSwitchesOff() {
        JsonNode flags = readFlags();

        assertThat(flags.propertyNames())
                .contains("Competitions", "Merch", "Gym", "Dashboard")
                .doesNotContain("Gyms", "GymsMap", "Members", "Timetable");
        // The shared test context switches competitions and merch on. Organisation switches stay off until an owner
        // saves one (src/test/resources/application.yml).
        assertThat(flags.at("/Competitions").asBoolean()).isTrue();
        assertThat(flags.at("/Merch").asBoolean()).isTrue();
        assertThat(flags.at("/Gym").asBoolean()).isFalse();
        assertThat(flags.at("/Dashboard").asBoolean()).isFalse();
    }

    @Test
    @Tag("#9162")
    void shouldNameTheCompetitionsSwitchForTheModuleAndLeaveMerchUnchanged() {
        JsonNode flags = readFlags();

        assertThat(flags.has("Competitions")).isTrue();
        assertThat(flags.has("Merch")).isTrue();
        assertThat(flags.propertyNames())
                .noneMatch(name -> name.toLowerCase(Locale.ROOT).contains("bjjeire"));
    }

    private JsonNode readFlags() {
        ResponseEntity<String> response = restTemplate.getForEntity(ApiRoutes.FEATURE_FLAG, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody());
    }
}
