package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** #9206: a feature switched on at one location stays off at the others. */
class FeatureLocationIT extends MongoIntegrationTest {
    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FeatureGuard featureGuard;

    @Test
    @Tag("#9206")
    void shouldReportBookingOnlyWhereItIsSwitchedOn() throws Exception {
        String other = location("Second mat", LocationState.OPEN);
        String closed = location("Closed mat", LocationState.CLOSED);
        put("Gym", "{\"scope\":\"allLocations\",\"version\":0}");
        put(
                "Booking",
                "{\"scope\":\"chosenLocations\",\"locationIds\":[\""
                        + OrganisationIds.BOOTSTRAP_LOCATION
                        + "\"],\"version\":0}");

        JsonNode locations = locations();

        assertThat(locations.has(OrganisationIds.BOOTSTRAP_LOCATION)).isTrue();
        assertThat(locations.has(other)).isTrue();
        assertThat(locations.has(closed)).isFalse();
        assertThat(locations
                        .at("/" + OrganisationIds.BOOTSTRAP_LOCATION + "/Booking")
                        .asBoolean())
                .isTrue();
        assertThat(locations.at("/" + other + "/Booking").asBoolean()).isFalse();
        assertThat(locations.at("/" + other + "/Gym").asBoolean()).isTrue();
        assertThat(locations.at("/" + other).has("Competitions")).isFalse();
        featureGuard.require(FeatureFlag.BOOKING, OrganisationIds.BOOTSTRAP_LOCATION);
        assertThatThrownBy(() -> featureGuard.require(FeatureFlag.BOOKING, other))
                .isInstanceOfSatisfying(ResponseStatusException.class, status -> {
                    assertThat(status.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(status.getBody().getType()).isEqualTo(ProblemTypes.NOT_FOUND);
                });
    }

    private void put(String feature, String json) {
        var response = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/" + feature, HttpMethod.PUT, jsonEntity(json), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private JsonNode locations() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        var response = restTemplate.exchange(
                ApiRoutes.FEATURE_FLAG + "/locations", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody());
    }

    private String location(String name, LocationState state) {
        return mongoTemplate
                .insert(OrganisationLocation.builder()
                        .name(name)
                        .timeZone("Europe/Dublin")
                        .currency("EUR")
                        .state(state)
                        .version(0L)
                        .build())
                .getId();
    }
}
