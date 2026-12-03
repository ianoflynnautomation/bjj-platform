package com.bjjeire.api.account;

import static com.bjjeire.api.account.AccountTestData.minimalProfileJson;
import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionStatus;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

/**
 * An account nobody signs in to for 3 years is warned, then deleted 30 days later unless its holder signs in (research
 * R9, FR-031). The clock is fixed at {@link #FIXED_NOW}, so time passes by moving the stored dates back.
 */
class AccountInactivitySweepIT extends MongoIntegrationTest {
    private static final String ME = ApiRoutes.ACCOUNT + "/me";
    private static final String NIAMH = "niamh";
    private static final String TOKEN = accountToken(NIAMH, FIXED_NOW.minus(Duration.ofDays(2000)));

    /** Three years before {@link #FIXED_NOW}, by the calendar. */
    private static final Instant THREE_YEARS_AGO =
            FIXED_NOW.atOffset(ZoneOffset.UTC).minusYears(3).toInstant();

    @Autowired
    private AccountInactivitySweep sweep;

    @Test
    @Tag("#7033")
    void shouldWarnAnAccountOnceAfterThreeYearsWithoutSignIn() {
        String accountId = account(THREE_YEARS_AGO.minusSeconds(1));

        sweep.sweep();

        MailMessage warning = mailer.awaitSent(1).getFirst();
        assertThat(warning.to()).isEqualTo(accountEmail(NIAMH));
        assertThat(warning.subject()).contains("account");
        assertThat(warning.body()).contains("30 days", "sign in");
        Account warned = mongoTemplate.findById(accountId, Account.class);
        assertThat(warned.getInactivityWarnedAt()).isEqualTo(FIXED_NOW);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountInactivityWarned)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                    assertThat(entry.getActor()).isEqualTo("INACTIVITY");
                });

        sweep.sweep();

        assertThat(mailer.sent()).hasSize(1);
        assertThat(mongoTemplate.findById(accountId, Account.class)).isNotNull();
    }

    @Test
    @Tag("#7033")
    void shouldLeaveAnAccountSignedInToWithinThreeYearsAlone() {
        String accountId = account(THREE_YEARS_AGO.plus(Duration.ofDays(1)));

        sweep.sweep();

        assertThat(mailer.sent()).isEmpty();
        assertThat(mongoTemplate.findById(accountId, Account.class).getInactivityWarnedAt())
                .isNull();
    }

    @Test
    @Tag("#7033")
    void shouldKeepTheAccountAndRestartTheThreeYearsWhenTheHolderSignsInAfterTheWarning() {
        String accountId = account(THREE_YEARS_AGO.minusSeconds(1));
        sweep.sweep();
        mailer.awaitSent(1);

        assertThat(get(TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);

        Account kept = mongoTemplate.findById(accountId, Account.class);
        assertThat(kept.getInactivityWarnedAt()).isNull();
        assertThat(kept.getLastSignInAt()).isEqualTo(FIXED_NOW);
        setWarnedAt(accountId, null);
        sweep.sweep();
        assertThat(mongoTemplate.findById(accountId, Account.class)).isNotNull();
        assertThat(mailer.sent()).hasSize(1);
    }

    @Test
    @Tag("#7033")
    void shouldWriteTheLastSignInAtMostOnceADay() {
        String accountId = account(FIXED_NOW.minus(Duration.ofHours(2)));

        get(TOKEN);

        assertThat(mongoTemplate.findById(accountId, Account.class).getLastSignInAt())
                .isEqualTo(FIXED_NOW.minus(Duration.ofHours(2)));

        setLastSignIn(accountId, FIXED_NOW.minus(Duration.ofDays(2)));
        get(TOKEN);

        assertThat(mongoTemplate.findById(accountId, Account.class).getLastSignInAt())
                .isEqualTo(FIXED_NOW);
    }

    @Test
    @Tag("#7033")
    void shouldStampTheFirstSignInWhenTheAccountIsCreated() {
        assertThat(restTemplate
                        .exchange(ME, HttpMethod.PUT, jsonEntity(minimalProfileJson(), TOKEN), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(mongoTemplate.findAll(Account.class).getFirst().getLastSignInAt())
                .isEqualTo(FIXED_NOW);
    }

    @Test
    @Tag("#7034")
    void shouldDeleteAWarnedAccountThirtyDaysLaterAsSelfServiceDeletionDoesRecordedAsAutomatic() {
        String accountId = account(THREE_YEARS_AGO.minus(Duration.ofDays(30)));
        setWarnedAt(accountId, FIXED_NOW.minus(Duration.ofDays(30)));
        MerchOrder guest = mongoTemplate.insert(order(accountEmail(NIAMH), null, OrderStatus.DISPATCHED));

        sweep.sweep();

        assertThat(mongoTemplate.findById(accountId, Account.class)).isNull();
        assertThat(mongoTemplate.findAll(DeletedAccount.class)).singleElement().satisfies(tombstone -> {
            assertThat(tombstone.getSubject()).isEqualTo(NIAMH);
            assertThat(tombstone.getDeletedBy()).isEqualTo(AccountDeletedBy.INACTIVITY);
        });
        assertThat(identityDirectory.deleted()).containsExactly(accountObjectId(NIAMH));
        assertThat(get(TOKEN).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(mongoTemplate.findById(guest.getId(), MerchOrder.class).getReleasedAt())
                .isEqualTo(FIXED_NOW);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountDeleted)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getActor()).isEqualTo("INACTIVITY");
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                });
        assertThat(mailer.sent()).isEmpty();
    }

    /**
     * Two pods sweep at once, or a sweep is retried: the deletion is claimed by a guarded update, so it runs once. A
     * claimed account no longer carries its warning, so a second sweep finds nothing to delete.
     */
    @Test
    @Tag("#7034")
    void shouldDeleteAWarnedAccountOnlyOnceWhenTwoSweepsRun() {
        String accountId = account(THREE_YEARS_AGO.minus(Duration.ofDays(30)));
        setWarnedAt(accountId, FIXED_NOW.minus(Duration.ofDays(30)));

        sweep.sweep();
        sweep.sweep();

        assertThat(mongoTemplate.findById(accountId, Account.class)).isNull();
        assertThat(identityDirectory.deleted()).hasSize(1);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountDeleted)
                .hasSize(1);
    }

    @Test
    @Tag("#7034")
    void shouldNotDeleteAWarnedAccountBeforeThirtyDaysHavePassed() {
        String accountId = account(THREE_YEARS_AGO.minus(Duration.ofDays(29)));
        setWarnedAt(accountId, FIXED_NOW.minus(Duration.ofDays(29)));

        sweep.sweep();

        assertThat(mongoTemplate.findById(accountId, Account.class)).isNotNull();
        assertThat(identityDirectory.deleted()).isEmpty();
    }

    @Test
    @Tag("#7034")
    void shouldSkipAnAccountWithAnOpenCompetitionSignUp() {
        String accountId = account(THREE_YEARS_AGO.minus(Duration.ofDays(60)));
        String competitionId = "665624c1ad01ce465c6cf490";
        mongoTemplate.insert(BjjEireCompetition.builder()
                .id(competitionId)
                .slug("still-published")
                .name("Published")
                .date(LocalDate.parse("2026-06-27"))
                .status(BjjEireCompetitionStatus.PUBLISHED)
                .version(0L)
                .build());
        mongoTemplate.insert(
                new Document("competitionId", competitionId)
                        .append("divisionId", "665624c1ad01ce465c6cf491")
                        .append("accountId", accountId)
                        .append("status", "CONFIRMED")
                        .append("active", true),
                "BjjEireCompetitionRegistration");

        sweep.sweep();
        assertThat(mailer.sent()).isEmpty();
        assertThat(mongoTemplate.findById(accountId, Account.class).getInactivityWarnedAt())
                .isNull();

        // Warned before the sign-up opened: still not deleted while it is open.
        setWarnedAt(accountId, FIXED_NOW.minus(Duration.ofDays(31)));
        sweep.sweep();
        assertThat(mongoTemplate.findById(accountId, Account.class)).isNotNull();
    }

    @Test
    @Tag("#7034")
    void shouldSkipAnAccountWithAPaidOrderStillToDispatchWhetherOwnedOrUnderItsEmail() {
        String owner = account(THREE_YEARS_AGO.minus(Duration.ofDays(60)));
        MerchOrder owned = mongoTemplate.insert(order("typed@example.test", owner, OrderStatus.CONFIRMED));

        sweep.sweep();
        // The mail is queued on another thread: the stored warning is what proves none was sent.
        assertThat(mongoTemplate.findById(owner, Account.class).getInactivityWarnedAt())
                .isNull();
        assertThat(mailer.sent()).isEmpty();
        setWarnedAt(owner, FIXED_NOW.minus(Duration.ofDays(31)));
        sweep.sweep();
        assertThat(mongoTemplate.findById(owner, Account.class)).isNotNull();

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(owned.getId())),
                new Update().set("status", OrderStatus.DISPATCHED).unset("accountId"),
                MerchOrder.class);
        mongoTemplate.insert(order(accountEmail(NIAMH), null, OrderStatus.CONFIRMED));
        sweep.sweep();
        assertThat(mongoTemplate.findById(owner, Account.class)).isNotNull();
    }

    private String account(Instant lastSignInAt) {
        assertThat(restTemplate
                        .exchange(ME, HttpMethod.PUT, jsonEntity(minimalProfileJson(), TOKEN), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        String id = mongoTemplate.findAll(Account.class).getFirst().getId();
        setLastSignIn(id, lastSignInAt);
        return id;
    }

    private void setLastSignIn(String accountId, Instant at) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(accountId)), Update.update("lastSignInAt", at), Account.class);
    }

    private void setWarnedAt(String accountId, Instant at) {
        Update update = at == null ? new Update().unset("inactivityWarnedAt") : Update.update("inactivityWarnedAt", at);
        mongoTemplate.updateFirst(Query.query(Criteria.where("_id").is(accountId)), update, Account.class);
    }

    private static MerchOrder order(String email, String accountId, OrderStatus status) {
        return MerchOrder.builder()
                .number("BJE-20260530-" + new org.bson.types.ObjectId().toHexString())
                .accountId(accountId)
                .status(status)
                .email(email)
                .totalCents(4500)
                .createdOnUtc(FIXED_NOW.minus(Duration.ofDays(1)))
                .retainUntil(FIXED_NOW.plus(Duration.ofDays(2000)))
                .build();
    }

    private org.springframework.http.ResponseEntity<String> get(String token) {
        return restTemplate.exchange(ME, HttpMethod.GET, jsonEntity(null, token), String.class);
    }
}
