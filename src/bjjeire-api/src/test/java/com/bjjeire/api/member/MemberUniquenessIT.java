package com.bjjeire.api.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.web.ProblemTypes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A member is unique by email, or by name and date of birth. Erasure keeps the id. */
class MemberUniquenessIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String PARENT = "family-parent";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @BeforeEach
    void gymOn() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/Gym", "{\"scope\":\"allLocations\",\"version\":0}", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldRefuseASecondMemberWithTheSameEmail() {
        assertThat(post(member("Aoife Byrne", "Aoife.Byrne@example.test", null)).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> duplicate = post(member("Other Aoife", "aoife.byrne@example.test", null));

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(duplicate).path("type").asString()).isEqualTo(ProblemTypes.MEMBER_EXISTS.toString());
    }

    @Test
    void shouldRefuseASecondMemberWithTheSameNameAndDateOfBirthWhenNeitherHasAnEmail() {
        assertThat(post(member("Cian Murphy", null, "2015-01-01")).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> duplicate = post(member("  cian   murphy ", null, "2015-01-01"));

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(duplicate).path("type").asString()).isEqualTo(ProblemTypes.MEMBER_EXISTS.toString());
    }

    @Test
    void shouldAskForADateOfBirthWhenTheMemberHasNoEmail() {
        ResponseEntity<String> missing = post(member("No Identity", null, null));

        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(body(missing).path("errors").get(0).path("errorCode").asString())
                .isEqualTo("IDENTITY_REQUIRED");
    }

    @Test
    void shouldBlankPersonalFieldsAndKeepTheIdWhenAMemberIsErased() {
        String id = body(post(member("Aoife Byrne", "aoife.byrne@example.test", "1992-04-12")))
                .path("id")
                .asString();

        ResponseEntity<String> erased = post(ApiRoutes.MEMBER + "/admin/" + id + "/erase", "{}", OWNER_TOKEN);

        assertThat(erased.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode shell = body(erased);
        assertThat(shell.path("id").asString()).isEqualTo(id);
        assertThat(shell.path("state").asString()).isEqualTo("deleted");
        assertThat(shell.path("name").asString()).isEmpty();
        assertThat(shell.at("/email").isMissingNode()).isTrue();
        assertThat(shell.at("/phone").isMissingNode()).isTrue();
        assertThat(shell.at("/dateOfBirth").isMissingNode()).isTrue();
        assertThat(listedIds()).doesNotContain(id);
        assertThat(body(get(ApiRoutes.MEMBER + "/admin/" + id, OWNER_TOKEN))
                        .path("state")
                        .asString())
                .isEqualTo("deleted");
        assertThat(post(member("Aoife Again", "aoife.byrne@example.test", null)).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void shouldNotKeepAMemberWhenThePlanDoesNotOpen() {
        String email = "retry.member@example.test";
        ResponseEntity<String> failed = post("""
                {"name":"Retry Member","email":"%s","homeLocationId":"%s","planId":"000000000000000000000099"}
                """.formatted(email, HERE));

        assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(mongoTemplate.find(Query.query(Criteria.where("email").is(email)), Member.class))
                .isEmpty();

        ResponseEntity<String> created = post("""
                {"name":"Retry Member","email":"%s","homeLocationId":"%s","planId":"%s"}
                """.formatted(email, HERE, planId()));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(created).path("state").asString()).isEqualTo(Member.ACTIVE);
    }

    @Test
    void shouldReturnAnEmptyFamilyWhenTheAccountIsNotAMemberAndRefuseStaff() {
        assertThat(get(ApiRoutes.ME_MEMBERSHIP, accountToken(PARENT)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(body(get(ApiRoutes.ME_MEMBERSHIP, accountToken(PARENT))).size())
                .isZero();
        assertThat(body(get(ApiRoutes.ME_FAMILY, accountToken(PARENT))).size()).isZero();
        assertThat(get(ApiRoutes.ME_MEMBERSHIP, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get(ApiRoutes.ME_FAMILY, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldShowTheAccountTheirMembershipAndTheFamilyTheyGuard() {
        String parentId =
                body(post("""
                        {"name":"Maeve Murphy","email":"maeve.murphy@example.test","homeLocationId":"%s",
                         "athleteId":"%s","planId":"%s"}
                        """.formatted(HERE, PARENT, planId()))).path("id").asString();
        String childId = body(post("""
                        {"name":"Cian Murphy","dateOfBirth":"2015-01-01","homeLocationId":"%s",
                         "guardianIds":["%s"]}
                        """.formatted(HERE, parentId))).path("id").asString();

        JsonNode memberships = body(get(ApiRoutes.ME_MEMBERSHIP, accountToken(PARENT)));
        assertThat(memberships).hasSize(1);
        assertThat(memberships.get(0).path("state").asString()).isEqualTo(Membership.ACTIVE);
        JsonNode family = body(get(ApiRoutes.ME_FAMILY, accountToken(PARENT)));
        assertThat(family).hasSize(1);
        assertThat(family.get(0).path("id").asString()).isEqualTo(childId);
        assertThat(family.get(0).path("name").asString()).isEqualTo("Cian Murphy");
        assertThat(family.get(0).at("/dateOfBirth").asString()).isEqualTo("2015-01-01");
    }

    private String planId() {
        ResponseEntity<String> created =
                post(ApiRoutes.MEMBERSHIP_PLAN + "/admin", """
                {"name":"Monthly","kind":"recurring","locationIds":["%s"],
                 "prices":[{"locationId":"%s","amount":7900,"currency":"EUR"}],
                 "period":"month","trialDays":0,"anyOpenHours":false,"active":true}
                """.formatted(HERE, HERE), OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return body(created).path("id").asString();
    }

    private static String member(String name, String email, String dateOfBirth) {
        String emailJson = email == null ? "" : ",\"email\":\"" + email + "\"";
        String dobJson = dateOfBirth == null ? "" : ",\"dateOfBirth\":\"" + dateOfBirth + "\"";
        return "{\"name\":\"" + name + "\"" + emailJson + dobJson + ",\"homeLocationId\":\"" + HERE + "\"}";
    }

    private List<String> listedIds() {
        List<String> ids = new ArrayList<>();
        for (JsonNode row : body(get(ApiRoutes.MEMBER + "/admin", OWNER_TOKEN)).path("data")) {
            ids.add(row.path("id").asString());
        }
        return ids;
    }

    private ResponseEntity<String> post(String json) {
        return post(ApiRoutes.MEMBER + "/admin", json, OWNER_TOKEN);
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.POST, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return restTemplate.exchange(path, HttpMethod.PUT, jsonEntity(json, token), String.class);
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }
}
