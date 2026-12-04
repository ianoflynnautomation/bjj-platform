package com.bjjeire.api.competition;

import static com.bjjeire.api.testsupport.RetiredNames.OLD_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class CompetitionMongoRepositoryIT extends MongoIntegrationTest {
    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldRejectASecondCompetitionWithTheSameSlug() {
        competitionRepository.insert(competition("bjjeire", CompetitionStatus.DRAFT, "2026-06-27"));

        assertThatThrownBy(() ->
                        competitionRepository.insert(competition("bjjeire", CompetitionStatus.DRAFT, "2026-07-27")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    /** FIXED_NOW is 2026-05-31T00:00Z, 01:00 on 31 May in Dublin. */
    @Test
    @Tag("#3006")
    @Tag("#3007")
    @Tag("#5002")
    void shouldListOnlyUpcomingPublishedCompetitionsEarliestDayThenName() throws Exception {
        competitionRepository.insert(competition("autumn", CompetitionStatus.PUBLISHED, "2026-09-12"));
        competitionRepository.insert(competition("today-b", CompetitionStatus.PUBLISHED, "2026-05-31"));
        competitionRepository.insert(competition("today-a", CompetitionStatus.PUBLISHED, "2026-05-31"));
        competitionRepository.insert(competition("passed", CompetitionStatus.PUBLISHED, "2026-05-30"));
        competitionRepository.insert(competition("finished", CompetitionStatus.FINISHED, "2026-07-14"));
        competitionRepository.insert(competition("cancelled", CompetitionStatus.CANCELLED, "2026-06-27"));
        competitionRepository.insert(competition("hidden", CompetitionStatus.DRAFT, "2026-06-10"));

        ResponseEntity<String> response =
                restTemplate.getForEntity(ApiRoutes.COMPETITION + "?page=1&pageSize=20", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.at("/pagination/totalItems").asInt()).isEqualTo(3);
        assertThat(body.at("/data").valueStream().map(item -> item.at("/slug").asString()))
                .containsExactly("today-a", "today-b", "autumn");
    }

    /** A finished, cancelled or passed competition leaves the list but keeps its page (#3009, edge cases). */
    @Test
    @Tag("#3009")
    void shouldStillServeAFinishedCancelledOrPassedCompetitionBySlug() {
        competitionRepository.insert(competition("passed", CompetitionStatus.PUBLISHED, "2026-05-30"));
        competitionRepository.insert(competition("finished", CompetitionStatus.FINISHED, "2026-03-14"));
        competitionRepository.insert(competition("cancelled", CompetitionStatus.CANCELLED, "2026-06-27"));

        for (String slug : new String[] {"passed", "finished", "cancelled"}) {
            assertThat(restTemplate
                            .getForEntity(ApiRoutes.COMPETITION + "/" + slug, String.class)
                            .getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }
    }

    /**
     * #3016, FR-010: the old prefix answers exactly as an address that never existed. The security catch-all asks an
     * anonymous caller to sign in first (401), and a signed-in organiser gets 404. Nothing redirects.
     */
    @Test
    @Tag("#3016")
    void shouldAnswerAtTheOldRoutesAsAtAnAddressThatNeverExisted() {
        competitionRepository.insert(competition("bjjeire", CompetitionStatus.PUBLISHED, "2026-06-27"));
        HttpStatusCode unknownAnonymous = restTemplate
                .getForEntity("/api/v1/no-such-feature", String.class)
                .getStatusCode();

        for (String path : new String[] {"/api/v1/" + OLD_NAME, "/api/v1/" + OLD_NAME + "/bjjeire"}) {
            ResponseEntity<String> anonymous = restTemplate.getForEntity(path, String.class);
            ResponseEntity<String> organiser =
                    restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null), String.class);

            assertThat(anonymous.getStatusCode()).as(path).isEqualTo(unknownAnonymous);
            assertThat(organiser.getStatusCode()).as(path).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(anonymous.getHeaders().getLocation()).as(path).isNull();
            assertThat(organiser.getHeaders().getLocation()).as(path).isNull();
        }
        ResponseEntity<String> post =
                restTemplate.exchange("/api/v1/" + OLD_NAME, HttpMethod.POST, jsonEntity("{}"), String.class);
        assertThat(post.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#5001")
    void shouldNotServeADraftBySlug() {
        competitionRepository.insert(competition("hidden", CompetitionStatus.DRAFT, "2026-06-27"));

        ResponseEntity<String> response = restTemplate.getForEntity(ApiRoutes.COMPETITION + "/hidden", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static Competition competition(String slug, CompetitionStatus status, String date) {
        return CompetitionTestData.competition(slug, status, LocalDate.parse(date));
    }
}
