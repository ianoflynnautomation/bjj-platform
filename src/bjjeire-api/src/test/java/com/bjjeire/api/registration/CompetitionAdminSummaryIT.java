package com.bjjeire.api.registration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.competition.Gender;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The admin overview's competition counts, and the lists filtered to exactly what each counts (#8003, #8006): the
 * Competitions open for sign-up, and the sign-ups awaiting payment across every competition.
 */
class CompetitionAdminSummaryIT extends RegistrationIntegrationTest {
    private static final String ADMIN = ApiRoutes.COMPETITION + "/admin";
    private static final String ADMIN_TOKEN = OWNER_TOKEN;
    private static final String AOIFE = accountToken("aoife");
    private static final String CIARAN = accountToken("ciaran");
    private static final String NIAMH = accountToken("niamh");

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#8003")
    void shouldCountCompetitionsOpenForSignUpAndSignUpsAwaitingPayment() {
        Division open = maleWhiteAdult("-76 kg");
        Competition first = publishedCompetition("open-1", null, open);
        Division second = maleWhiteAdult("-82 kg");
        Competition withRoom = publishedCompetition("open-2", 5, second);
        seedCompetitionsThatAreNotOpen();
        saveProfiles();
        confirmedSignUp(AOIFE, first, open);
        assertThat(signUp(CIARAN, first.getId(), open.getId()).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(signUp(NIAMH, withRoom.getId(), second.getId()).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> summary = admin("/summary", ADMIN_TOKEN);

        assertThat(summary.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(summary).at("/openForSignUp").asLong()).isEqualTo(2);
        assertThat(json(summary).at("/awaitingPayment").asLong()).isEqualTo(2);
    }

    @Test
    @Tag("#8003")
    void shouldCountZeroWhenNothingNeedsDoing() {
        JsonNode summary = json(admin("/summary", ADMIN_TOKEN));

        assertThat(summary.at("/openForSignUp").isNumber()).isTrue();
        assertThat(summary.at("/openForSignUp").asLong()).isZero();
        assertThat(summary.at("/awaitingPayment").asLong()).isZero();
    }

    @Test
    @Tag("#8003")
    void shouldFilterTheCompetitionsToExactlyThoseOpenForSignUp() {
        Competition open = publishedCompetition("open-1", null, maleWhiteAdult("-76 kg"));
        Competition withRoom = publishedCompetition("open-2", 5, maleWhiteAdult("-82 kg"));
        seedCompetitionsThatAreNotOpen();

        JsonNode list = json(admin("?openForSignUp=true&page=1&pageSize=20", ADMIN_TOKEN));

        assertThat(ids(list, "/id")).containsExactlyInAnyOrder(open.getId(), withRoom.getId());
        assertThat(list.at("/data/0/registrationState").asString()).isEqualTo("OPEN");
        assertThat(list.at("/pagination/totalItems").asLong())
                .isEqualTo(json(admin("/summary", ADMIN_TOKEN))
                        .at("/openForSignUp")
                        .asLong());
        assertThat(json(admin("?openForSignUp=false", ADMIN_TOKEN))
                        .at("/pagination/totalItems")
                        .asLong())
                .isEqualTo(4);
        assertThat(json(admin("", ADMIN_TOKEN)).at("/pagination/totalItems").asLong())
                .isEqualTo(6);
    }

    @Test
    @Tag("#8003")
    void shouldListTheSignUpsAwaitingPaymentAcrossEveryCompetition() {
        Division open = maleWhiteAdult("-76 kg");
        Competition first = publishedCompetition("open-1", null, open);
        Division second = maleWhiteAdult("-82 kg");
        Competition other = publishedCompetition("open-2", null, second);
        saveProfiles();
        confirmedSignUp(AOIFE, first, open);
        signUp(CIARAN, first.getId(), open.getId());
        signUp(NIAMH, other.getId(), second.getId());

        ResponseEntity<String> awaiting = admin("/registration?status=AWAITING_PAYMENT", ADMIN_TOKEN);

        assertThat(awaiting.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode list = json(awaiting);
        assertThat(ids(list, "/displayName")).containsExactlyInAnyOrder("Ciaran Byrne", "Niamh Byrne");
        assertThat(ids(list, "/competitionId")).containsExactlyInAnyOrder(first.getId(), other.getId());
        // Each row names its competition, so the list never depends on which competitions a client has loaded.
        assertThat(ids(list, "/competitionName")).containsExactlyInAnyOrder(first.getName(), other.getName());
        assertThat(ids(list, "/status")).containsOnly("AWAITING_PAYMENT");
        assertThat(list.at("/pagination/totalItems").asLong())
                .isEqualTo(json(admin("/summary", ADMIN_TOKEN))
                        .at("/awaitingPayment")
                        .asLong());
        assertThat(json(admin("/registration?status=CONFIRMED", ADMIN_TOKEN))
                        .at("/data/0/displayName")
                        .asString())
                .isEqualTo("Aoife Byrne");
        assertThat(admin("/registration?status=LOST", ADMIN_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#8006")
    void shouldRefuseTheCompetitionSummaryAndSignUpListToAnyoneWhoIsNotTheOrganiser() {
        record Caller(String token, HttpStatus expected) {}
        List<String> failures = new ArrayList<>();
        for (Caller caller : List.of(
                new Caller(null, HttpStatus.UNAUTHORIZED),
                new Caller(ACCOUNT_TOKEN, HttpStatus.FORBIDDEN),
                new Caller(ACCOUNT_TOKEN_WITHOUT_SCOPE, HttpStatus.FORBIDDEN),
                new Caller(FRONT_DESK_TOKEN, HttpStatus.FORBIDDEN))) {
            for (String path : List.of("/summary", "/registration?status=AWAITING_PAYMENT", "?openForSignUp=true")) {
                // Front desk may view sign-ups (spec 007 FR-001a): only the summary and the competition list are
                // refused.
                if (FRONT_DESK_TOKEN.equals(caller.token()) && path.startsWith("/registration")) {
                    continue;
                }
                ResponseEntity<String> refused = admin(path, caller.token());
                if (refused.getStatusCode().value() != caller.expected().value()) {
                    failures.add(path + " with " + caller.token() + ": " + refused.getStatusCode());
                }
            }
        }
        assertThat(failures).isEmpty();
    }

    /** A draft, a full one, one not open yet and one closed: four competitions none of which takes sign-ups now. */
    private void seedCompetitionsThatAreNotOpen() {
        insertCompetition("draft", CompetitionStatus.DRAFT, OPENS_AT, CLOSES_AT, null, maleWhiteAdult("-76 kg"));
        Competition full = publishedCompetition("full", 1, maleWhiteAdult("-76 kg"));
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(full.getId())),
                new Update().set("placesTaken", 1),
                Competition.class);
        insertCompetition(
                "later",
                CompetitionStatus.PUBLISHED,
                Instant.parse("2026-06-01T09:00:00Z"),
                CLOSES_AT,
                null,
                maleWhiteAdult("-76 kg"));
        insertCompetition(
                "closed",
                CompetitionStatus.PUBLISHED,
                OPENS_AT,
                FIXED_NOW.minusSeconds(60),
                null,
                maleWhiteAdult("-76 kg"));
    }

    private void saveProfiles() {
        saveProfile(AOIFE, "Aoife", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        saveProfile(CIARAN, "Ciaran", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
        saveProfile(NIAMH, "Niamh", Gender.MALE, Belt.WHITE, ADULT_BIRTH_DATE);
    }

    private ResponseEntity<String> admin(String path, String token) {
        return restTemplate.exchange(ADMIN + path, HttpMethod.GET, jsonEntity(null, token), String.class);
    }

    private JsonNode json(ResponseEntity<String> response) {
        return objectMapper.readTree(response.getBody());
    }

    private static List<String> ids(JsonNode list, String field) {
        List<String> values = new ArrayList<>();
        list.at("/data").forEach(row -> values.add(row.at(field).asString()));
        return values;
    }
}
