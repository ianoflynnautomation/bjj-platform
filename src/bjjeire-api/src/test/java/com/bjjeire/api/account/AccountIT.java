package com.bjjeire.api.account;

import static com.bjjeire.api.account.AccountTestData.minimalProfileJson;
import static com.bjjeire.api.account.AccountTestData.profileJson;
import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.gym.Gym;
import com.bjjeire.api.gym.GymStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The signed-in account holder's own account, end to end against MongoDB (competitions BE2, accounts US1). */
class AccountIT extends MongoIntegrationTest {
    private static final String ME = ApiRoutes.ACCOUNT + "/me";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @Tag("#5007")
    void shouldShowAnEmptyUnsavedProfileBeforeTheFirstSave() throws Exception {
        ResponseEntity<String> response = get(ACCOUNT_TOKEN);

        // Owner's decision 2026-11-15: no 404 on a first visit. The email from the sign-in is already known.
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.at("/saved").asBoolean()).isFalse();
        assertThat(body.at("/profileComplete").asBoolean()).isFalse();
        assertThat(body.at("/email").asString()).isEqualTo(accountEmail(ACCOUNT_SUBJECT));
        assertThat(absent(body.at("/firstName"))).isTrue();
        assertThat(mongoTemplate.count(new Query(), Account.class)).isZero();
    }

    @Test
    @Tag("#5007")
    void shouldShowASavedProfileBackToTheCompetitor() throws Exception {
        ResponseEntity<String> saved = put(profileJson("Aoife"), ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(get(ACCOUNT_TOKEN).getBody());
        assertThat(body.at("/firstName").asString()).isEqualTo("Aoife");
        assertThat(body.at("/competitorDetails/middleName").asString()).isEqualTo("Máire");
        assertThat(body.at("/lastName").asString()).isEqualTo("Byrne");
        assertThat(body.at("/competitorDetails/nationality").asString()).isEqualTo("IE");
        assertThat(body.at("/competitorDetails/dateOfBirth").asString()).isEqualTo("1990-04-12");
        assertThat(body.at("/competitorDetails/gender").asString()).isEqualTo("FEMALE");
        assertThat(body.at("/competitorDetails/belt").asString()).isEqualTo("BLUE");
        assertThat(body.at("/competitorDetails/academy/name").asString()).isEqualTo("Team X");
        assertThat(body.at("/competitorDetails/affiliation").asString()).isEqualTo("Alliance");
        assertThat(body.at("/competitorDetails/phone").asString()).isEqualTo("+353 87 123 4567");
        assertThat(body.at("/competitorDetails/address/city").asString()).isEqualTo("Dublin");
        assertThat(body.at("/profileComplete").asBoolean()).isTrue();
        assertThat(body.at("/saved").asBoolean()).isTrue();
        // The email comes from the token, never from the body.
        assertThat(body.at("/email").asString()).isEqualTo(accountEmail(ACCOUNT_SUBJECT));
        assertThat(body.has("id")).isFalse();
        assertThat(body.has("subject")).isFalse();
        assertThat(body.has("issuer")).isFalse();
    }

    @Test
    @Tag("#5007")
    void shouldKeepTheProfileKeyedByIssuerAndSubjectAndAuditEachSave() {
        put(profileJson("Aoife"), ACCOUNT_TOKEN);
        put(profileJson("Aoibhinn"), ACCOUNT_TOKEN);

        List<Account> stored = mongoTemplate.findAll(Account.class);
        assertThat(stored).singleElement().satisfies(competitor -> {
            assertThat(competitor.getIssuer()).isEqualTo(ACCOUNT_ISSUER);
            assertThat(competitor.getSubject()).isEqualTo(ACCOUNT_SUBJECT);
            assertThat(competitor.getFirstName()).isEqualTo("Aoibhinn");
            assertThat(competitor.getCreatedOnUtc()).isEqualTo(FIXED_NOW);
            assertThat(competitor.getCreatedBy()).isEqualTo(ACCOUNT_SUBJECT);
            assertThat(competitor.getUpdatedOnUtc()).isEqualTo(FIXED_NOW);
        });
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .extracting(AuditLogEntry::getAction)
                .containsExactly(AuditAction.Create, AuditAction.Update);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .allSatisfy(entry -> assertThat(entry.getEntityType()).isEqualTo(Account.ENTITY_NAME));
    }

    @Test
    @Tag("#5007")
    void shouldReportAnIncompleteProfileThatCannotSignUpYet() throws Exception {
        ResponseEntity<String> saved = put(minimalProfileJson(), ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(saved.getBody()).at("/profileComplete").asBoolean())
                .isFalse();
    }

    @Test
    @Tag("#7003")
    void shouldCreateAnAccountFromBasicDetailsAloneWithNoCompetitorDetails() throws Exception {
        ResponseEntity<String> saved = put(minimalProfileJson(), ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(saved.getBody());
        assertThat(body.at("/saved").asBoolean()).isTrue();
        assertThat(body.at("/firstName").asString()).isEqualTo("Aoife");
        assertThat(body.at("/lastName").asString()).isEqualTo("Byrne");
        assertThat(absent(body.at("/competitorDetails"))).isTrue();
        assertThat(body.at("/profileComplete").asBoolean()).isFalse();
        Account stored = mongoTemplate.findAll(Account.class).getFirst();
        assertThat(stored.getCompetitorDetails()).isNull();
        assertThat(mongoTemplate
                        .getCollection(Account.ENTITY_NAME)
                        .find()
                        .first()
                        .containsKey("dateOfBirth"))
                .isFalse();
    }

    @Test
    @Tag("#7003")
    void shouldTrimTheNamesAndRefuseOnesLongerThanSixtyCharacters() throws Exception {
        JsonNode trimmed =
                objectMapper.readTree(put("{ \"firstName\": \"  Aoife \", \"lastName\": \" Byrne  \" }", ACCOUNT_TOKEN)
                        .getBody());
        assertThat(trimmed.at("/firstName").asString()).isEqualTo("Aoife");
        assertThat(trimmed.at("/lastName").asString()).isEqualTo("Byrne");

        String tooLong = "a".repeat(61);
        ResponseEntity<String> refused =
                put("{ \"firstName\": \"%s\", \"lastName\": \"%s\" }".formatted(tooLong, tooLong), ACCOUNT_TOKEN);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper.readTree(refused.getBody()).at("/errors").findValuesAsString("field"))
                .contains("FirstName", "LastName");
    }

    @Test
    @Tag("#7004")
    void shouldBeCompleteOnlyOnceTheCompetitorDetailsHoldEverythingASignUpNeeds() throws Exception {
        put(minimalProfileJson(), ACCOUNT_TOKEN);
        JsonNode partial = objectMapper.readTree(put(AccountTestData.partialCompetitorDetailsJson(), ACCOUNT_TOKEN)
                .getBody());
        assertThat(partial.at("/competitorDetails/dateOfBirth").asString()).isEqualTo("1990-04-12");
        assertThat(partial.at("/profileComplete").asBoolean()).isFalse();

        JsonNode complete =
                objectMapper.readTree(put(profileJson("Aoife"), ACCOUNT_TOKEN).getBody());
        assertThat(complete.at("/profileComplete").asBoolean()).isTrue();
    }

    /** A save from a page that shows basic details only, such as the shop's account, keeps the competitor details. */
    @Test
    @Tag("#7004")
    void shouldKeepTheStoredCompetitorDetailsWhenASaveCarriesBasicDetailsOnly() throws Exception {
        put(profileJson("Aoife"), ACCOUNT_TOKEN);

        JsonNode renamed =
                objectMapper.readTree(put("{ \"firstName\": \"Aoibhinn\", \"lastName\": \"Byrne\" }", ACCOUNT_TOKEN)
                        .getBody());

        assertThat(renamed.at("/firstName").asString()).isEqualTo("Aoibhinn");
        assertThat(renamed.at("/competitorDetails/belt").asString()).isEqualTo("BLUE");
        assertThat(renamed.at("/profileComplete").asBoolean()).isTrue();
    }

    @Test
    @Tag("#5010")
    void shouldNeverCreateTwoProfilesForOneIdentity() throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<CompletableFuture<ResponseEntity<String>>> saves = java.util.stream.IntStream.range(0, 8)
                    .mapToObj(i ->
                            CompletableFuture.supplyAsync(() -> put(profileJson("Aoife" + i), ACCOUNT_TOKEN), pool))
                    .toList();
            for (CompletableFuture<ResponseEntity<String>> save : saves) {
                assertThat(save.get().getStatusCode()).isEqualTo(HttpStatus.OK);
            }
        }

        long profiles = mongoTemplate.count(
                Query.query(Criteria.where("issuer")
                        .is(ACCOUNT_ISSUER)
                        .and("subject")
                        .is(ACCOUNT_SUBJECT)),
                Account.class);
        assertThat(profiles).isEqualTo(1);
    }

    @Test
    @Tag("#5008")
    void shouldTakeTheAcademyNameFromTheDirectoryGym() throws Exception {
        Gym gym = mongoTemplate.insert(
                Gym.builder().name("Directory Gym").status(GymStatus.Active).build());

        ResponseEntity<String> saved = put(
                profileJson("Aoife", "{ \"gymId\": \"%s\", \"name\": \"typed over\" }".formatted(gym.getId()), "null"),
                ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(saved.getBody());
        assertThat(body.at("/competitorDetails/academy/gymId").asString()).isEqualTo(gym.getId());
        assertThat(body.at("/competitorDetails/academy/name").asString()).isEqualTo("Directory Gym");
        assertThat(absent(body.at("/competitorDetails/affiliation"))).isTrue();
    }

    @Test
    @Tag("#5008")
    void shouldRefuseAGymThatIsNotInTheDirectory() throws Exception {
        ResponseEntity<String> saved =
                put(profileJson("Aoife", "{ \"gymId\": \"665624c1ad01ce465c6cf456\" }", "null"), ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper
                        .readTree(saved.getBody())
                        .at("/errors/0/errorCode")
                        .asString())
                .isEqualTo("UNKNOWN_GYM");
        assertThat(mongoTemplate.count(new Query(), Account.class)).isZero();
    }

    /** A gym visitors cannot see (draft, rejected, closed) is not in the directory for this purpose either. */
    @Test
    @Tag("#5008")
    void shouldRefuseAGymThatIsNotPublicInTheDirectory() throws Exception {
        Gym draft = mongoTemplate.insert(
                Gym.builder().name("Hidden Draft Gym").status(GymStatus.Draft).build());

        ResponseEntity<String> saved =
                put(profileJson("Aoife", "{ \"gymId\": \"%s\" }".formatted(draft.getId()), "null"), ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(saved.getBody()).doesNotContain("Hidden Draft Gym");
    }

    /** A gym removed from the directory after it was chosen must not stop the competitor saving other changes. */
    @Test
    @Tag("#5008")
    void shouldKeepAChosenGymThatHasSinceLeftTheDirectory() throws Exception {
        Gym gym = mongoTemplate.insert(
                Gym.builder().name("Closing Gym").status(GymStatus.Active).build());
        String academy = "{ \"gymId\": \"%s\" }".formatted(gym.getId());
        put(profileJson("Aoife", academy, "null"), ACCOUNT_TOKEN);
        mongoTemplate.remove(gym);

        ResponseEntity<String> resaved = put(profileJson("Aoibhinn", academy, "null"), ACCOUNT_TOKEN);

        assertThat(resaved.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(resaved.getBody());
        assertThat(body.at("/firstName").asString()).isEqualTo("Aoibhinn");
        assertThat(body.at("/competitorDetails/academy/name").asString()).isEqualTo("Closing Gym");
    }

    @Test
    @Tag("#5008")
    void shouldAcceptATypedAcademyNameOrNoAcademyAndAnOptionalAffiliation() throws Exception {
        JsonNode typed = objectMapper.readTree(
                put(profileJson("Aoife", "{ \"name\": \"  My Garage  \" }", "\"  \""), ACCOUNT_TOKEN)
                        .getBody());
        assertThat(typed.at("/competitorDetails/academy/name").asString()).isEqualTo("My Garage");
        assertThat(absent(typed.at("/competitorDetails/academy/gymId"))).isTrue();
        assertThat(absent(typed.at("/competitorDetails/affiliation"))).isTrue();

        JsonNode none = objectMapper.readTree(
                put(profileJson("Aoife", "null", "\"Alliance\""), ACCOUNT_TOKEN).getBody());
        assertThat(absent(none.at("/competitorDetails/academy"))).isTrue();
        assertThat(none.at("/competitorDetails/affiliation").asString()).isEqualTo("Alliance");
    }

    @Test
    void shouldAnswerValidationErrorsInTheUsualProblemShape() throws Exception {
        ResponseEntity<String> saved =
                put("{ \"firstName\": \"\", \"competitorDetails\": { \"nationality\": \"XX\" } }", ACCOUNT_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        JsonNode body = objectMapper.readTree(saved.getBody());
        assertThat(body.at("/type").asString()).isEqualTo("urn:bjjeire:validation-error");
        assertThat(body.at("/errors").findValuesAsString("field"))
                .contains("FirstName", "LastName", "CompetitorDetails.DateOfBirth", "CompetitorDetails.Nationality");
    }

    /** The API leaves null fields out of the body. */
    private static boolean absent(JsonNode node) {
        return node.isMissingNode() || node.isNull();
    }

    private ResponseEntity<String> get(String token) {
        return restTemplate.exchange(ME, HttpMethod.GET, jsonEntity(null, token), String.class);
    }

    private ResponseEntity<String> put(String body, String token) {
        return restTemplate.exchange(ME, HttpMethod.PUT, jsonEntity(body, token), String.class);
    }
}
