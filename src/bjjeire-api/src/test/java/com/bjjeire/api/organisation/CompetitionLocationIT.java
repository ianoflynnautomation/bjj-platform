package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.CompetitionTestData;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** A competition takes its location's time zone and currency (#9111, #9113). */
class CompetitionLocationIT extends MongoIntegrationTest {
    private static final String LOCATIONS = ApiRoutes.ORGANISATION + "/admin/location";
    private static final String DIVISION =
            "[{\"discipline\":\"GI\",\"gender\":\"MALE\",\"ageCategory\":\"ADULT\",\"belt\":\"WHITE\",\"weightClass\":\"-76 kg\"}]";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9113")
    @Tag("#9111")
    void shouldHostACompetitionInTheLocationsZoneAndCurrency() throws Exception {
        String newYork = createdLocation("New York Open", "US", "America/New_York", "USD");
        // 23:00 in New York on 15 June 2026 is 03:00 UTC on 16 June, after the Irish day has ended.
        String command =
                competitionJson(newYork, "ny-open", "2026-06-15", "2026-06-01T12:00:00Z", "2026-06-16T03:00:00Z");
        ResponseEntity<String> created =
                restTemplate.postForEntity(ApiRoutes.COMPETITION, jsonEntity(command), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode draft = objectMapper.readTree(created.getBody());
        assertThat(draft.at("/locationId").asString()).isEqualTo(newYork);
        assertThat(draft.at("/timeZone").asString()).isEqualTo("America/New_York");
        assertThat(draft.at("/currency").asString()).isEqualTo("USD");

        String id = draft.at("/id").asString();
        ResponseEntity<String> published =
                restTemplate.postForEntity(ApiRoutes.COMPETITION + "/" + id + "/publish", jsonEntity(""), String.class);
        assertThat(published.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> page = restTemplate.getForEntity(ApiRoutes.COMPETITION + "/ny-open", String.class);
        JsonNode shown = objectMapper.readTree(page.getBody());
        assertThat(shown.at("/timeZone").asString()).isEqualTo("America/New_York");
        assertThat(shown.at("/currency").asString()).isEqualTo("USD");
        assertThat(shown.at("/locationId").asString()).isEqualTo(newYork);

        String dublinCommand = competitionJson(
                OrganisationIds.BOOTSTRAP_LOCATION,
                "dublin-open",
                "2026-06-15",
                "2026-06-01T12:00:00Z",
                "2026-06-16T03:00:00Z");
        ResponseEntity<String> dublin =
                restTemplate.postForEntity(ApiRoutes.COMPETITION, jsonEntity(dublinCommand), String.class);
        assertThat(dublin.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String dublinId = objectMapper.readTree(dublin.getBody()).at("/id").asString();
        ResponseEntity<String> refused = restTemplate.postForEntity(
                ApiRoutes.COMPETITION + "/" + dublinId + "/publish", jsonEntity(""), String.class);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(refused.getBody()).contains("urn:bjjeire:invalid-window");

        ResponseEntity<String> missing = restTemplate.postForEntity(
                ApiRoutes.COMPETITION,
                jsonEntity(competitionJson(
                                OrganisationIds.BOOTSTRAP_LOCATION,
                                "no-location",
                                "2026-06-27",
                                "2026-05-01T09:00:00Z",
                                "2026-06-20T20:00:00Z")
                        .replace("\"locationId\":\"" + OrganisationIds.BOOTSTRAP_LOCATION + "\",", "")),
                String.class);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9111")
    void shouldKeepACompetitionUpcomingUntilItsOwnDayEnds() throws Exception {
        String losAngeles = createdLocation("Los Angeles Open", "US", "America/Los_Angeles", "USD");
        Competition stillToday =
                CompetitionTestData.competition("la-today", CompetitionStatus.PUBLISHED, LocalDate.parse("2026-05-30"));
        stillToday.setLocationId(losAngeles);
        mongoTemplate.insert(stillToday);
        Competition yesterdaysIrish = CompetitionTestData.competition(
                "dublin-yesterday", CompetitionStatus.PUBLISHED, LocalDate.parse("2026-05-30"));
        yesterdaysIrish.setLocationId(OrganisationIds.BOOTSTRAP_LOCATION);
        mongoTemplate.insert(yesterdaysIrish);

        ResponseEntity<String> page = restTemplate.getForEntity(ApiRoutes.COMPETITION, String.class);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        String body = page.getBody();
        assertThat(body).contains("la-today");
        assertThat(body).doesNotContain("dublin-yesterday");
        assertThat(body).contains("America/Los_Angeles");
    }

    private String createdLocation(String name, String country, String zone, String currency) throws Exception {
        String body = """
                {"name":"%s","address":{"street":"1 Main Street","postcode":"10001","city":"City","country":"%s"},
                 "timeZone":"%s","currency":"%s"}""".formatted(name, country, zone, currency);
        ResponseEntity<String> created = restTemplate.postForEntity(LOCATIONS, jsonEntity(body), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return objectMapper.readTree(created.getBody()).at("/id").asString();
    }

    private static String competitionJson(String locationId, String slug, String date, String opens, String closes) {
        return """
                {"slug":"%s","locationId":"%s","name":"Hosted","date":"%s",
                 "venue":{"address":"1 Main Street","venue":"Hall"},
                 "entryFeeCents":2500,"registrationOpensAt":"%s","registrationClosesAt":"%s",
                 "divisions":%s}""".formatted(slug, locationId, date, opens, closes, DIVISION);
    }
}
