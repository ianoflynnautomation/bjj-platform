package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Owner feature switches: the list, the plan, the needs, and who may change them. */
class FeatureAdminIT extends MongoIntegrationTest {
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9200")
    void shouldListEveryFeatureWithItsPlanScopeAndNeeds() throws Exception {
        JsonNode list = body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN));

        assertThat(list.isArray()).isTrue();
        assertThat(names(list)).doesNotContain("Gym").contains("Members", "Timetable", "Booking", "Dashboard");
        JsonNode members = row(list, "Members");
        assertThat(members.at("/follows").asString()).isEqualTo("Gym");
        assertThat(members.at("/descriptionKey").asString()).isEqualTo("Members");
        assertThat(members.at("/entitled").asBoolean()).isTrue();
        assertThat(members.at("/scope").asString()).isEqualTo("off");
        assertThat(members.at("/version").asLong()).isZero();
        assertThat(row(list, "Booking").at("/needs").toString()).contains("Timetable");
    }

    @Test
    @Tag("#9201")
    void shouldPreviewEssentialsWithoutWriting() throws Exception {
        JsonNode preview = body(postPreset("{\"preset\":\"essentials\",\"dryRun\":true}"));

        assertThat(preview.at("/dryRun").asBoolean()).isTrue();
        assertThat(preview.at("/changes").toString()).contains("Gym");
        assertThat(mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), FeatureSetting.class))
                .isZero();
    }

    @Test
    @Tag("#9201")
    void shouldApplyEssentialsAndSwitchOffWhatItDoesNotKeep() throws Exception {
        assertThat(put("Gym", allLocations(0), OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(put("Booking", allLocations(0), OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode applied = body(postPreset("{\"preset\":\"essentials\",\"dryRun\":false,\"confirmImpact\":true}"));

        assertThat(applied.at("/dryRun").asBoolean()).isFalse();
        assertThat(scopeOf("Gym")).isEqualTo("allLocations");
        assertThat(scopeOf("Attendance")).isEqualTo("allLocations");
        assertThat(scopeOf("BeltTracking")).isEqualTo("allLocations");
        assertThat(scopeOf("Dashboard")).isEqualTo("allLocations");
        assertThat(scopeOf("Booking")).isEqualTo("off");
    }

    @Test
    @Tag("#9202")
    void shouldRefuseAFeatureThePlanDoesNotInclude() throws Exception {
        entitlements.replace(Set.of("Gym"));

        ResponseEntity<String> response = put("Booking", allLocations(0), OWNER_TOKEN);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).contains("urn:bjjeire:feature-not-entitled");
        assertThat(response.getBody()).contains("Booking is not included in this organisation's plan.");
        assertThat(mongoTemplate.findAll(FeatureSetting.class)).isEmpty();
    }

    @Test
    @Tag("#9203")
    void shouldNameTheFeatureANewOneNeeds() throws Exception {
        ResponseEntity<String> refused = put("Booking", allLocations(0), OWNER_TOKEN);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(refused.getBody()).contains("urn:bjjeire:feature-needs");
        assertThat(objectMapper.readTree(refused.getBody()).at("/missing").toString())
                .contains("Timetable");
        assertThat(mongoTemplate.findAll(FeatureSetting.class)).isEmpty();

        assertThat(put("Gym", allLocations(0), OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(put("Booking", allLocations(0), OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @Tag("#9205")
    void shouldRefuseAnyoneWhoIsNotTheOwner() {
        for (String token : new String[] {MANAGER_TOKEN, COACH_TOKEN, FRONT_DESK_TOKEN}) {
            ResponseEntity<String> response = get(ApiRoutes.FEATURE_ADMIN, token);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).contains("urn:bjjeire:forbidden");
        }
    }

    @Test
    void shouldRefuseMembersAndAnInsightsLocationChoice() throws Exception {
        ResponseEntity<String> members = put("Members", allLocations(0), OWNER_TOKEN);
        assertThat(members.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(members.getBody()).contains("Switch Gym");

        String chosen = "{\"scope\":\"chosenLocations\",\"locationIds\":[\"" + OrganisationIds.BOOTSTRAP_LOCATION
                + "\"],\"version\":0}";
        ResponseEntity<String> dashboard = put("Dashboard", chosen, OWNER_TOKEN);
        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(dashboard.getBody()).contains("\"field\":\"Scope\"");
    }

    @Test
    void shouldRejectAStaleVersionAndAMissingOne() throws Exception {
        assertThat(put("Gym", allLocations(0), OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<String> stale = put("Gym", allLocations(0), OWNER_TOKEN);
        assertThat(stale.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(stale.getBody()).contains("urn:bjjeire:conflict");

        ResponseEntity<String> missing = put("Attendance", "{\"scope\":\"allLocations\"}", OWNER_TOKEN);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missing.getBody()).contains("\"field\":\"Version\"");
    }

    @Test
    void shouldKeepTheAgentSwitchWhenAPresetRuns() throws Exception {
        assertThat(put("Gym", "{\"scope\":\"allLocations\",\"agent\":true,\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entitlements.replace(Set.of("Gym"));

        ResponseEntity<String> applied = postPreset("{\"preset\":\"complete\",\"dryRun\":false}");

        assertThat(applied.getStatusCode()).isEqualTo(HttpStatus.OK);
        FeatureSetting gym = mongoTemplate.findAll(FeatureSetting.class).stream()
                .filter(setting -> "Gym".equals(setting.getFeature()))
                .findFirst()
                .orElseThrow();
        assertThat(gym.isAgent()).isTrue();
    }

    private ResponseEntity<String> postPreset(String json) {
        return restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/preset", HttpMethod.POST, jsonEntity(json, OWNER_TOKEN), String.class);
    }

    private ResponseEntity<String> put(String feature, String json, String token) {
        return restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/" + feature, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private JsonNode body(ResponseEntity<String> response) throws Exception {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody());
    }

    private String scopeOf(String feature) {
        return mongoTemplate.findAll(FeatureSetting.class).stream()
                .filter(setting -> feature.equals(setting.getFeature()))
                .map(FeatureSetting::getScope)
                .findFirst()
                .orElseThrow();
    }

    private static String allLocations(long version) {
        return "{\"scope\":\"allLocations\",\"version\":" + version + "}";
    }

    private static java.util.List<String> names(JsonNode list) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (JsonNode row : list) {
            names.add(row.path("feature").asString());
        }
        return names;
    }

    private static JsonNode row(JsonNode list, String feature) {
        for (JsonNode row : list) {
            if (feature.equals(row.path("feature").asString())) {
                return row;
            }
        }
        throw new AssertionError(feature);
    }
}
