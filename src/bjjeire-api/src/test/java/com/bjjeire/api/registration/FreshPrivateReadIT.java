package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

/**
 * An admin read and the holder's own read of a sign-up show a change on the next call (#9151). The change is written
 * straight to MongoDB, so a cache filled by the first read would still serve the old status.
 */
@Tag("#9151")
class FreshPrivateReadIT extends RegistrationIntegrationTest {
    private static final String AOIFE = accountToken("aoife");
    private static final String ADMIN = ApiRoutes.COMPETITION + "/admin/registration";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldReturnAChangedSignUpOnTheNextAdminAndAccountRead() throws Exception {
        Division division = maleWhiteAdult("-76 kg");
        Competition competition = publishedCompetition("fresh-signup", 5, division);
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        signUp(AOIFE, competition.getId(), division.getId());
        CompetitionRegistration registration = onlyRegistration();

        assertThat(ownStatus()).isEqualTo("AWAITING_PAYMENT");
        assertThat(adminStatus("AWAITING_PAYMENT")).isEqualTo("AWAITING_PAYMENT");

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(registration.getId())),
                Update.update("status", RegistrationStatus.EXPIRED),
                CompetitionRegistration.class);

        assertThat(ownStatus()).isEqualTo("EXPIRED");
        assertThat(adminStatus("EXPIRED")).isEqualTo("EXPIRED");
        assertThat(restTemplate
                        .exchange(
                                ADMIN + "?status=AWAITING_PAYMENT",
                                HttpMethod.GET,
                                jsonEntity("", "integration-test-token"),
                                String.class)
                        .getBody())
                .doesNotContain(registration.getId());
    }

    private String ownStatus() throws Exception {
        var response = restTemplate.exchange(
                ApiRoutes.REGISTRATION + "/me", HttpMethod.GET, jsonEntity("", AOIFE), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody()).at("/0/status").asString();
    }

    private String adminStatus(String status) throws Exception {
        var response = restTemplate.exchange(
                ADMIN + "?status=" + status, HttpMethod.GET, jsonEntity("", "integration-test-token"), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody()).at("/data/0/status").asString();
    }
}
