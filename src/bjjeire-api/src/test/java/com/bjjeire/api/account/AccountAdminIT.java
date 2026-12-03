package com.bjjeire.api.account;

import static com.bjjeire.api.account.AccountTestData.profileJson;
import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionStatus;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.time.LocalDate;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The organiser handles account requests that arrive by email (accounts User Story 7, research R8): find by exact
 * email, view, delete with the self-service rules. No editing.
 */
class AccountAdminIT extends MongoIntegrationTest {
    private static final String ADMIN = ApiRoutes.ACCOUNT + "/admin";
    private static final String ME = ApiRoutes.ACCOUNT + "/me";
    private static final String ORGANISER = "integration-test-token";
    private static final String AOIFE = "aoife";

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * #7030: the exact email, in any letter case and with surrounding spaces, finds the account with its basic details,
     * competitor details, sign-ups and linked orders (owned and guest by verified email). Another person's order is not
     * among them.
     */
    @Test
    @Tag("#7030")
    void shouldFindTheAccountByItsExactEmailWithItsDetailsSignUpsAndLinkedOrders() throws Exception {
        String accountId = saveAccount(AOIFE);
        String competitionId = "665624c1ad01ce465c6cf490";
        mongoTemplate.insert(BjjEireCompetition.builder()
                .id(competitionId)
                .slug("summer-open")
                .name("Summer Open")
                .date(LocalDate.parse("2026-06-27"))
                .status(BjjEireCompetitionStatus.PUBLISHED)
                .version(0L)
                .build());
        mongoTemplate.insert(
                new Document("competitionId", competitionId)
                        .append("divisionId", "665624c1ad01ce465c6cf491")
                        .append("accountId", accountId)
                        .append("status", "CONFIRMED")
                        .append("active", true)
                        .append("displayName", "Aoife Byrne"),
                "BjjEireCompetitionRegistration");
        MerchOrder owned = mongoTemplate.insert(order("BJE-OWNED", accountId, accountEmail(AOIFE)));
        MerchOrder guest = mongoTemplate.insert(order("BJE-GUEST", null, accountEmail(AOIFE)));
        mongoTemplate.insert(order("BJE-OTHER", null, "someone-else@example.test"));

        ResponseEntity<String> found = find("  " + accountEmail(AOIFE).toUpperCase(java.util.Locale.ROOT) + " ");

        assertThat(found.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(found.getBody());
        assertThat(body.at("/id").asString()).isEqualTo(accountId);
        assertThat(body.at("/email").asString()).isEqualTo(accountEmail(AOIFE));
        assertThat(body.at("/firstName").asString()).isEqualTo("Aoife");
        assertThat(body.at("/lastName").asString()).isEqualTo("Byrne");
        assertThat(body.at("/createdAt").isMissingNode()).isFalse();
        assertThat(body.at("/competitorDetails/belt").asString()).isEqualTo("BLUE");
        assertThat(body.at("/competitorDetails/phone").asString()).isEqualTo("+353 87 123 4567");
        assertThat(body.at("/signUps")).hasSize(1);
        assertThat(body.at("/signUps/0/competitionName").asString()).isEqualTo("Summer Open");
        assertThat(body.at("/signUps/0/competitionDate").asString()).isEqualTo("2026-06-27");
        assertThat(body.at("/signUps/0/status").asString()).isEqualTo("CONFIRMED");
        assertThat(body.at("/orders")).hasSize(2);
        assertThat(body.at("/orders"))
                .extracting(order -> order.at("/number").asString())
                .containsExactlyInAnyOrder(owned.getNumber(), guest.getNumber());
        assertThat(body.at("/orders/0/status").asString()).isEqualTo("CONFIRMED");
        assertThat(body.at("/orders/0/totalCents").asInt()).isEqualTo(4500);
    }

    /** #7030: no partial email, other address or name lists an account: the search is by the whole email only. */
    @Test
    @Tag("#7030")
    void shouldAnswerNotFoundForAPartialEmailOrANameOrAnUnknownEmail() throws Exception {
        saveAccount(AOIFE);

        for (String query :
                new String[] {"aoife", "example.test", "aoife@example", "Aoife", "nobody@example.test", " ", ".*"}) {
            assertThat(find(query).getStatusCode()).as(query).isEqualTo(HttpStatus.NOT_FOUND);
        }
        ResponseEntity<String> missing =
                restTemplate.exchange(ADMIN, HttpMethod.GET, jsonEntity(null, ORGANISER), String.class);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper
                        .readTree(missing.getBody())
                        .at("/errors/0/field")
                        .asString())
                .isEqualTo("Email");
    }

    /** #7030: should two identities hold one email, the one signed in to most recently is the person who wrote. */
    @Test
    @Tag("#7030")
    void shouldShowTheMostRecentlySignedInAccountWhenTwoIdentitiesShareTheEmail() throws Exception {
        String current = saveAccount(AOIFE);
        mongoTemplate.insert(Account.builder()
                .issuer("https://other-issuer.example.test/v2.0")
                .subject("older-identity")
                .email(accountEmail(AOIFE))
                .firstName("Older")
                .lastName("Identity")
                .lastSignInAt(FIXED_NOW.minus(Duration.ofDays(400)))
                .build());

        JsonNode body = objectMapper.readTree(find(accountEmail(AOIFE)).getBody());

        assertThat(body.at("/id").asString()).isEqualTo(current);
    }

    /**
     * #7031: the organiser's deletion has the results of self-service deletion (#7022, #7023): the account is erased,
     * earlier sessions are refused, the tenant identity removal is requested, linked orders are released, and the
     * deletion is recorded as made by the organiser.
     */
    @Test
    @Tag("#7031")
    void shouldDeleteTheAccountWithTheSelfServiceResultsAndRecordTheOrganiserAsActor() {
        String token = accountToken(AOIFE, FIXED_NOW.minusSeconds(60));
        String accountId = saveAccount(token);
        MerchOrder owned = mongoTemplate.insert(order("BJE-OWNED", accountId, accountEmail(AOIFE)));
        MerchOrder guest = mongoTemplate.insert(order("BJE-GUEST", null, accountEmail(AOIFE)));

        ResponseEntity<String> deleted = delete(accountId, ORGANISER);

        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(mongoTemplate.count(new Query(), Account.class)).isZero();
        assertThat(get(ME, token).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(identityDirectory.deleted()).containsExactly(accountObjectId(AOIFE));
        assertThat(mongoTemplate.findAll(DeletedAccount.class))
                .singleElement()
                .extracting(DeletedAccount::getDeletedBy)
                .isEqualTo(AccountDeletedBy.ORGANISER);
        for (MerchOrder before : new MerchOrder[] {owned, guest}) {
            MerchOrder after = mongoTemplate.findById(before.getId(), MerchOrder.class);
            assertThat(after.getReleasedAt()).as(before.getNumber()).isEqualTo(FIXED_NOW);
            assertThat(after.getAccountId()).isNull();
            assertThat(after.getStatus()).isEqualTo(before.getStatus());
        }
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountDeleted
                        || entry.getAction() == AuditAction.AccountOrdersReleased)
                .hasSize(2)
                .allSatisfy(entry -> {
                    assertThat(entry.getActor()).isEqualTo("ORGANISER");
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                });
        assertThat(mongoTemplate.findAll(Document.class, "AuditLog"))
                .allSatisfy(entry -> assertThat(entry.toJson()).doesNotContain(accountEmail(AOIFE), "Aoife"));
        assertThat(find(accountEmail(AOIFE)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /** #7031: the refusal of #7027 holds for the organiser too, and nothing is erased or released. */
    @Test
    @Tag("#7031")
    void shouldRefuseTheOrganisersDeletionWhileASignUpIsOpen() throws Exception {
        String accountId = saveAccount(AOIFE);
        mongoTemplate.insert(
                new Document("competitionId", "665624c1ad01ce465c6cf456")
                        .append("divisionId", "665624c1ad01ce465c6cf457")
                        .append("accountId", accountId)
                        .append("status", "AWAITING_PAYMENT")
                        .append("active", true),
                "BjjEireCompetitionRegistration");
        MerchOrder guest = mongoTemplate.insert(order("BJE-GUEST", null, accountEmail(AOIFE)));

        ResponseEntity<String> refused = delete(accountId, ORGANISER);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(objectMapper.readTree(refused.getBody()).at("/type").asString())
                .isEqualTo("urn:bjjeire:account-deletion-blocked");
        assertThat(mongoTemplate.count(new Query(), Account.class)).isOne();
        assertThat(mongoTemplate.count(new Query(), DeletedAccount.class)).isZero();
        assertThat(identityDirectory.deleted()).isEmpty();
        assertThat(mongoTemplate.findById(guest.getId(), MerchOrder.class).getReleasedAt())
                .isNull();
    }

    /** #7031: an undispatched paid order never blocks the organiser's deletion (FR-021): it is released and kept. */
    @Test
    @Tag("#7031")
    void shouldNotLetAnUndispatchedPaidOrderBlockTheOrganisersDeletion() {
        String accountId = saveAccount(AOIFE);
        mongoTemplate.insert(order("BJE-PAID", accountId, accountEmail(AOIFE)));

        assertThat(delete(accountId, ORGANISER).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(mongoTemplate.count(new Query(), Account.class)).isZero();
    }

    @Test
    @Tag("#7031")
    void shouldAnswerNotFoundForAnUnknownAccount() {
        assertThat(delete("665624c1ad01ce465c6cf4ff", ORGANISER).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(delete("not-an-id", ORGANISER).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * #7032: an account holder (even one whose token carries the writer scope's name), a workforce reader, and an
     * anonymous caller are refused both routes, and the account is untouched.
     */
    @Test
    @Tag("#7032")
    void shouldRefuseEveryoneButTheOrganiser() {
        String accountId = saveAccount(AOIFE);
        String brian = accountToken("brian");
        saveAccount(brian);

        for (String token : new String[] {brian, accountToken(AOIFE), ACCOUNT_TOKEN_WITHOUT_SCOPE, READER_TOKEN}) {
            assertThat(get(ADMIN + "?email=" + accountEmail(AOIFE), token).getStatusCode())
                    .as("GET " + token)
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(delete(accountId, token).getStatusCode())
                    .as("DELETE " + token)
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(get(ADMIN + "?email=" + accountEmail(AOIFE), null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(delete(accountId, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(mongoTemplate.count(new Query(), Account.class)).isEqualTo(2);
    }

    /** #7032: the organiser cannot change an account's details: no PUT or PATCH route exists under the admin path. */
    @Test
    @Tag("#7032")
    void shouldOfferTheOrganiserNoWayToChangeAnAccount() {
        String accountId = saveAccount(AOIFE);

        for (String path : new String[] {ADMIN, ADMIN + "/" + accountId}) {
            for (HttpMethod method : new HttpMethod[] {HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.POST}) {
                ResponseEntity<String> refused = restTemplate.exchange(
                        path, method, jsonEntity(profileJson("Changed"), ORGANISER), String.class);
                assertThat(refused.getStatusCode()).as(method + " " + path).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
            }
        }
        assertThat(mongoTemplate.findById(accountId, Account.class).getFirstName())
                .isEqualTo("Aoife");
    }

    private String saveAccount(String subjectOrToken) {
        String token = subjectOrToken.startsWith(ACCOUNT_TOKEN_AS) ? subjectOrToken : accountToken(subjectOrToken);
        assertThat(restTemplate
                        .exchange(ME, HttpMethod.PUT, jsonEntity(profileJson("Aoife"), token), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        String subject = token.substring(ACCOUNT_TOKEN_AS.length()).split("~", 2)[0];
        return mongoTemplate
                .findOne(
                        Query.query(org.springframework.data.mongodb.core.query.Criteria.where("subject")
                                .is(subject)),
                        Account.class)
                .getId();
    }

    private ResponseEntity<String> find(String email) {
        return restTemplate.exchange(
                ADMIN + "?email={email}", HttpMethod.GET, jsonEntity(null, ORGANISER), String.class, email);
    }

    private ResponseEntity<String> get(String path, String token) {
        return restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null, token), String.class);
    }

    private ResponseEntity<String> delete(String accountId, String token) {
        return restTemplate.exchange(ADMIN + "/" + accountId, HttpMethod.DELETE, jsonEntity(null, token), String.class);
    }

    private static MerchOrder order(String number, String accountId, String email) {
        return MerchOrder.builder()
                .number(number)
                .accountId(accountId)
                .status(OrderStatus.CONFIRMED)
                .email(email)
                .totalCents(4500)
                .createdOnUtc(FIXED_NOW.minus(Duration.ofDays(1)))
                .retainUntil(FIXED_NOW.plus(Duration.ofDays(2000)))
                .build();
    }
}
