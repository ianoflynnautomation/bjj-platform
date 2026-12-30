package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.organisation.OrganisationDataMove;
import com.bjjeire.api.organisation.OrganisationIds;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Spec 007 FR-002, FR-005, FR-006: owners, changes that apply at once, and support access. */
class StaffManagementIT extends StaffIntegrationTest {
    private static final String SECOND_OWNER_ID = "5af000000000000000000005";
    private static final String AT_BOOTSTRAP = "[\"" + OrganisationIds.BOOTSTRAP_LOCATION + "\"]";

    @Autowired
    private StaffBootstrap staffBootstrap;

    @Autowired
    private OrganisationDataMove dataMove;

    @Test
    @Tag("#9104")
    void shouldRefuseToDemoteOrRemoveTheOnlyActiveOwner() {
        ResponseEntity<String> demoted = update(OWNER_LOGIN_ID, "MANAGER", AT_BOOTSTRAP, 0, OWNER_TOKEN);
        ResponseEntity<String> removed = remove(OWNER_LOGIN_ID, OWNER_TOKEN);

        for (ResponseEntity<String> refused : List.of(demoted, removed)) {
            assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(body(refused).at("/type").asString()).isEqualTo("urn:bjjeire:last-owner");
        }
        StaffLogin owner = mongoTemplate.findById(OWNER_LOGIN_ID, StaffLogin.class);
        assertThat(owner.getRole()).isEqualTo(StaffRole.OWNER);
        assertThat(owner.getState()).isEqualTo(StaffLoginState.ACTIVE);
    }

    @Test
    @Tag("#9104")
    void shouldLetAnOwnerStepDownWhenAnotherOwnerRemains() {
        insertStaff(SECOND_OWNER_ID, "second@example.test", "Second Owner", StaffRole.OWNER, List.of());

        assertThat(update(OWNER_LOGIN_ID, "MANAGER", AT_BOOTSTRAP, 0, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        // The former owner's next request is a manager's.
        assertThat(get(ApiRoutes.STAFF_ADMIN_LOGINS, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** Two owners demoting each other at the same moment: one wins, and one owner is left. */
    @Test
    @Tag("#9104")
    void shouldKeepOneOwnerWhenTwoOwnersDemoteEachOtherAtOnce() throws Exception {
        insertStaff(SECOND_OWNER_ID, "second@example.test", "Second Owner", StaffRole.OWNER, List.of());
        String secondToken = staffToken(SECOND_OWNER_ID, StaffRole.OWNER);
        CountDownLatch start = new CountDownLatch(1);

        CompletableFuture<ResponseEntity<String>> first = CompletableFuture.supplyAsync(() -> {
            await(start);
            return update(SECOND_OWNER_ID, "MANAGER", AT_BOOTSTRAP, 0, OWNER_TOKEN);
        });
        CompletableFuture<ResponseEntity<String>> second = CompletableFuture.supplyAsync(() -> {
            await(start);
            return update(OWNER_LOGIN_ID, "MANAGER", AT_BOOTSTRAP, 0, secondToken);
        });
        start.countDown();

        List<HttpStatus> statuses = List.of(
                HttpStatus.valueOf(first.get().getStatusCode().value()),
                HttpStatus.valueOf(second.get().getStatusCode().value()));
        long owners = mongoTemplate.count(
                Query.query(
                        Criteria.where("role").is(StaffRole.OWNER).and("state").is(StaffLoginState.ACTIVE)),
                StaffLogin.class);
        assertThat(owners).isEqualTo(1);
        // The loser is refused as the last owner, or, if its request reads the winner's change first, as no
        // longer an owner. Never a server error.
        assertThat(statuses).containsOnlyOnce(HttpStatus.OK);
        assertThat(statuses)
                .filteredOn(status -> status != HttpStatus.OK)
                .singleElement()
                .isIn(HttpStatus.CONFLICT, HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9105")
    void shouldApplyARoleChangeToTheNextRequestWithAnOldToken() {
        assertThat(get(ApiRoutes.PRODUCT + "/admin", MANAGER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(update(MANAGER_LOGIN_ID, "COACH", AT_BOOTSTRAP, 0, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        // Same token, issued as a manager: the request follows the login as it is now.
        assertThat(get(ApiRoutes.PRODUCT + "/admin", MANAGER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body(get(ApiRoutes.STAFF_ME, MANAGER_TOKEN)).at("/role").asString())
                .isEqualTo("COACH");
    }

    @Test
    @Tag("#9105")
    void shouldEndARemovedPersonsSessionsAndSignIns() {
        invite("leaver@example.test", "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        ResponseEntity<String> session = redeem(linkTokenMailedTo("leaver@example.test"));
        String access = accessToken(session);
        String refresh = refreshCookie(session);
        String id = body(session).at("/staff/id").asString();

        assertThat(remove(id, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(get(ApiRoutes.STAFF_ME, access).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(refresh).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        restTemplate.postForEntity(
                ApiRoutes.STAFF_SESSION + "/link",
                jsonEntity("{ \"email\": \"leaver@example.test\" }", null),
                String.class);
        assertThat(mailer.sent())
                .filteredOn(mail -> mail.to().equals("leaver@example.test"))
                .hasSize(1);
        // Listed no more.
        assertThat(body(get(ApiRoutes.STAFF_ADMIN_LOGINS, OWNER_TOKEN)).at("/data"))
                .noneMatch(row -> id.equals(row.at("/id").asString()));
    }

    @Test
    @Tag("#9105")
    void shouldRefuseAStaleChange() {
        assertThat(update(COACH_LOGIN_ID, "FRONT_DESK", AT_BOOTSTRAP, 7, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9106")
    void shouldGiveAnOperatorAnOwnersAccessRecordEveryActionAndEndWhenTheOwnerEndsIt() {
        ResponseEntity<String> granted = grant("operator@platform.example", 4, OWNER_TOKEN);
        assertThat(granted.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String grantId = body(granted).at("/id").asString();
        assertThat(body(granted).at("/endsAt").asString()).isEqualTo("2026-05-31T04:00:00Z");

        ResponseEntity<String> support = redeem(linkTokenMailedTo("operator@platform.example"));
        String operator = accessToken(support);
        assertThat(body(support).at("/staff/support").asBoolean()).isTrue();

        // An owner's access to the organisation's data...
        assertThat(get(ApiRoutes.ORDER + "/admin", operator).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get(ApiRoutes.STAFF_ADMIN_LOGINS, operator).getStatusCode()).isEqualTo(HttpStatus.OK);
        // ...but not to support access itself.
        assertThat(grant("another@platform.example", 1, operator).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(restTemplate
                        .postForEntity(
                                ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/" + grantId + "/end",
                                jsonEntity("", operator),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // Every request is recorded, allowed or not, and the owner reads the record.
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("supportGrantId").is(grantId)), AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.SupportRequest)
                .extracting(AuditLogEntry::getEntityType)
                .contains("GET " + ApiRoutes.ORDER + "/admin", "POST " + ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS);
        assertThat(body(get(ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/" + grantId + "/action", OWNER_TOKEN))
                        .at("/data"))
                .extracting(row -> row.at("/entityType").asString())
                .contains("GET " + ApiRoutes.ORDER + "/admin");

        assertThat(restTemplate
                        .postForEntity(
                                ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/" + grantId + "/end",
                                jsonEntity("", OWNER_TOKEN),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(get(ApiRoutes.ORDER + "/admin", operator).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(refreshCookie(support)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    /** FR-006: support access leaves no standing login behind, so an operator cannot add or change staff. */
    @Test
    @Tag("#9106")
    void shouldRefuseAnOperatorEveryChangeToStaffLogins() {
        grant("operator@platform.example", 1, OWNER_TOKEN);
        String operator = accessToken(redeem(linkTokenMailedTo("operator@platform.example")));
        long loginsBefore = mongoTemplate.count(new Query(), StaffLogin.class);
        String ownerLogin = ApiRoutes.STAFF_ADMIN_LOGINS + "/" + OWNER_LOGIN_ID;

        assertThat(get(ApiRoutes.STAFF_ADMIN_LOGINS, operator).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(invite("operator@platform.example", "OWNER", "[]", operator).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        for (HttpMethod method : List.of(HttpMethod.PUT, HttpMethod.DELETE)) {
            assertThat(restTemplate
                            .exchange(
                                    ownerLogin,
                                    method,
                                    jsonEntity("{\"role\":\"MANAGER\",\"locationIds\":" + AT_BOOTSTRAP + "}", operator),
                                    String.class)
                            .getStatusCode())
                    .as(method.name())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(restTemplate
                        .postForEntity(ownerLogin + "/invite", jsonEntity("", operator), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(mongoTemplate.count(new Query(), StaffLogin.class)).isEqualTo(loginsBefore);
        assertThat(mongoTemplate.findById(OWNER_LOGIN_ID, StaffLogin.class).getRole())
                .isEqualTo(StaffRole.OWNER);
    }

    /**
     * What the organisation uses is the owner's own decision (ADR-0032), so support access cannot read or change it.
     */
    @Test
    @Tag("#9106")
    @Tag("#9205")
    void shouldRefuseAnOperatorTheFeatureSwitches() {
        assertThat(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
        grant("operator@platform.example", 1, OWNER_TOKEN);
        String operator = accessToken(redeem(linkTokenMailedTo("operator@platform.example")));

        assertThat(get(ApiRoutes.FEATURE_ADMIN, operator).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(restTemplate
                        .exchange(
                                ApiRoutes.FEATURE_ADMIN + "/Booking",
                                HttpMethod.PUT,
                                jsonEntity("{}", operator),
                                String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(restTemplate
                        .postForEntity(ApiRoutes.FEATURE_ADMIN + "/preset", jsonEntity("{}", operator), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9106")
    void shouldEndSupportAccessOnItsOwnAtItsEndTime() {
        String grantId = body(grant("operator@platform.example", 1, OWNER_TOKEN))
                .at("/id")
                .asString();
        String operator = accessToken(redeem(linkTokenMailedTo("operator@platform.example")));
        // The grant's end time passes: move it into the past rather than the clock forward.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(grantId)),
                new Update().set("endsAt", FIXED_NOW.minusSeconds(1)),
                SupportGrant.class);
        // A change made outside the API reaches each copy within 30 seconds; this test empties the cache instead.
        clearStaffDirectory();

        assertThat(get(ApiRoutes.ORDER + "/admin", operator).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Tag("#9106")
    void shouldRefuseAGrantLongerThanEightHours() {
        assertThat(grant("operator@platform.example", 9, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(grant("operator@platform.example", 0, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9132")
    void shouldInviteTheFirstOwnerOnceWhenTheOrganisationHasNone() {
        mongoTemplate.remove(new Query(), StaffLogin.class);
        clearStaffDirectory();

        assertThat(staffBootstrap.inviteFirstOwner()).isPresent();
        assertThat(staffBootstrap.inviteFirstOwner()).isEmpty();

        assertThat(mailer.sent())
                .filteredOn(mail -> mail.to().equals("organiser@example.test"))
                .hasSize(1);
        ResponseEntity<String> owner = redeem(linkTokenMailedTo("organiser@example.test"));
        assertThat(body(owner).at("/staff/role").asString()).isEqualTo("OWNER");
        assertThat(get(ApiRoutes.COMPETITION + "/admin", accessToken(owner)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    /** The configured email already belongs to someone who still works here: bootstrap leaves that login alone. */
    @Test
    @Tag("#9132")
    void shouldLeaveAnExistingStaffLoginWithTheOwnerEmailAsItIs() {
        mongoTemplate.remove(new Query(), StaffLogin.class);
        insertStaff(
                SECOND_OWNER_ID,
                "organiser@example.test",
                "Mary Manager",
                StaffRole.MANAGER,
                List.of(OrganisationIds.BOOTSTRAP_LOCATION));
        clearStaffDirectory();

        assertThat(staffBootstrap.inviteFirstOwner()).isEmpty();

        StaffLogin manager = mongoTemplate.findById(SECOND_OWNER_ID, StaffLogin.class);
        assertThat(manager.getRole()).isEqualTo(StaffRole.MANAGER);
        assertThat(manager.getState()).isEqualTo(StaffLoginState.ACTIVE);
        assertThat(mailer.sent()).isEmpty();
    }

    /** Two copies starting at once: the first owner is invited once. */
    @Test
    @Tag("#9132")
    void shouldInviteTheFirstOwnerOnceWhenTwoCopiesStartTogether() throws Exception {
        mongoTemplate.remove(new Query(), StaffLogin.class);
        clearStaffDirectory();
        CountDownLatch start = new CountDownLatch(1);

        List<CompletableFuture<Boolean>> starts = List.of(
                CompletableFuture.supplyAsync(() -> {
                    await(start);
                    return staffBootstrap.inviteFirstOwner().isPresent();
                }),
                CompletableFuture.supplyAsync(() -> {
                    await(start);
                    return staffBootstrap.inviteFirstOwner().isPresent();
                }));
        start.countDown();

        assertThat(List.of(starts.get(0).get(), starts.get(1).get())).containsExactlyInAnyOrder(true, false);
        assertThat(mongoTemplate.count(new Query(), StaffLogin.class)).isEqualTo(1);
        assertThat(mailer.sent())
                .filteredOn(mail -> mail.to().equals("organiser@example.test"))
                .hasSize(1);
    }

    @Test
    @Tag("#9132")
    void shouldInviteNobodyWhileAnOwnerExists() {
        assertThat(staffBootstrap.inviteFirstOwner()).isEmpty();
        assertThat(mailer.sent()).isEmpty();
    }

    /**
     * The athlete sign-in is unchanged by the move (US4): the same issuer and subject find the same account, which the
     * move leaves as it was, and the token still carries the account role and nothing else.
     */
    @Test
    @Tag("#9131")
    void shouldSignAnAthleteInToTheSameAccountAfterTheMove() {
        mongoTemplate.insert(Account.builder()
                .issuer(ACCOUNT_ISSUER)
                .subject("athlete-before-move")
                .email("aoife@example.test")
                .firstName("Aoife")
                .lastName("Byrne")
                .build());

        dataMove.move();
        ResponseEntity<String> me = get(ApiRoutes.ACCOUNT + "/me", accountToken("athlete-before-move"));

        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body(me).at("/firstName").asString()).isEqualTo("Aoife");
        assertThat(mongoTemplate.count(new Query(), Account.class)).isEqualTo(1);
        assertThat(get(ApiRoutes.STAFF_ME, accountToken("athlete-before-move")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#9133")
    void shouldGiveAnAthleteTokenNoStaffRight() {
        for (String path : List.of(
                ApiRoutes.STAFF_ME,
                ApiRoutes.STAFF_ADMIN_LOGINS,
                ApiRoutes.COMPETITION + "/admin",
                ApiRoutes.ORDER + "/admin",
                ApiRoutes.ORGANISATION + "/admin")) {
            assertThat(get(path, ACCOUNT_TOKEN).getStatusCode()).as(path).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    /** Spec 007 slice 5: the admin's old Microsoft work sign-in is not accepted anywhere. */
    @Test
    @Tag("#9132")
    void shouldRefuseAMicrosoftWorkToken() {
        for (String path : List.of(ApiRoutes.COMPETITION + "/admin", ApiRoutes.STAFF_ME, "/actuator/metrics")) {
            assertThat(get(path, WORKFORCE_TOKEN).getStatusCode()).as(path).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    @Autowired
    private StaffDirectory staffDirectory;

    private void clearStaffDirectory() {
        staffDirectory.clear();
    }

    private ResponseEntity<String> update(String id, String role, String locations, long version, String token) {
        return restTemplate.exchange(
                ApiRoutes.STAFF_ADMIN_LOGINS + "/" + id,
                HttpMethod.PUT,
                jsonEntity(
                        "{ \"displayName\": \"Someone\", \"role\": \"" + role + "\", \"locationIds\": " + locations
                                + ", \"version\": " + version + " }",
                        token),
                String.class);
    }

    private ResponseEntity<String> remove(String id, String token) {
        return restTemplate.exchange(
                ApiRoutes.STAFF_ADMIN_LOGINS + "/" + id, HttpMethod.DELETE, jsonEntity(null, token), String.class);
    }

    private ResponseEntity<String> grant(String operator, int hours, String token) {
        return restTemplate.postForEntity(
                ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS,
                jsonEntity(
                        "{ \"operatorEmail\": \"" + operator + "\", \"reason\": \"Stripe set-up\", \"hours\": " + hours
                                + " }",
                        token),
                String.class);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}
