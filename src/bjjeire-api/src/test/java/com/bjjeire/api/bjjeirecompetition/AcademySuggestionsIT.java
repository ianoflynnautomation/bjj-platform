package com.bjjeire.api.bjjeirecompetition;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Academy suggestions (spec 006, #9013): names already public on confirmed sign-ups, nothing from private profiles. */
class AcademySuggestionsIT extends MongoIntegrationTest {
    private static final String ACADEMIES = ApiRoutes.BJJEIRE_COMPETITION + "/academies";
    private static final String REGISTRATIONS = "BjjEireCompetitionRegistration";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#9013")
    void shouldSuggestNamesFromConfirmedSignUpsOnlyWithTheMostFrequentSpelling() {
        signUp("CONFIRMED", "Gym X");
        signUp("CONFIRMED", "Gym X");
        signUp("CONFIRMED", "gým  x ");
        signUp("CONFIRMED", "Gymnasium Kilkenny");
        signUp("AWAITING_PAYMENT", "Gym Unpaid");
        signUp("CANCELLED", "Gym Cancelled");
        mongoTemplate.insert(
                new Document("firstName", "Aoife")
                        .append("competitorDetails", new Document("academy", new Document("name", "Gym Private"))),
                Account.ENTITY_NAME);

        ResponseEntity<String> response = suggest("GYM");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(names(response)).containsExactly("Gym X", "Gymnasium Kilkenny");
        for (JsonNode entry : objectMapper.readTree(response.getBody())) {
            assertThat(entry.propertyNames()).containsExactly("name");
        }
    }

    @Test
    @Tag("#9013")
    void shouldMatchAnywhereInTheNameIgnoringAccents() {
        signUp("CONFIRMED", "Team Éire Dublin");

        assertThat(names(suggest("eire"))).containsExactly("Team Éire Dublin");
        assertThat(names(suggest("nobody"))).isEmpty();
    }

    @Test
    @Tag("#9013")
    void shouldAnswerAtMostTenOrderedBySignUpCountThenName() {
        for (int i = 0; i < 12; i++) {
            signUp("CONFIRMED", "Academy %02d".formatted(i));
        }
        signUp("CONFIRMED", "Academy 11");

        List<String> names = names(suggest("academy"));

        assertThat(names).hasSize(10);
        assertThat(names.getFirst()).isEqualTo("Academy 11");
        assertThat(names.subList(1, 10)).isSorted();
    }

    @ParameterizedTest
    @Tag("#9013")
    @ValueSource(strings = {"", "g", "  g  ", "a-name-that-is-far-too-long-for-the-limit-of-forty"})
    void shouldRefuseAQueryOutsideTwoToFortyCharacters(String query) {
        ResponseEntity<String> response = suggest(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper.readTree(response.getBody()).at("/type").asString())
                .isEqualTo("urn:bjjeire:validation-error");
    }

    @Test
    @Tag("#9013")
    void shouldRefuseAMissingQuery() {
        assertThat(restTemplate.getForEntity(ACADEMIES, String.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private void signUp(String status, String academy) {
        mongoTemplate.insert(
                new Document("competitionId", "c1")
                        .append("divisionId", "d1")
                        .append("status", status)
                        .append("displayName", "Someone")
                        .append("academy", new Document("name", academy)),
                REGISTRATIONS);
    }

    private ResponseEntity<String> suggest(String query) {
        return restTemplate.getForEntity(ACADEMIES + "?q={q}", String.class, query);
    }

    private List<String> names(ResponseEntity<String> response) {
        List<String> names = new ArrayList<>();
        objectMapper
                .readTree(response.getBody())
                .forEach(entry -> names.add(entry.at("/name").asString()));
        return names;
    }
}
