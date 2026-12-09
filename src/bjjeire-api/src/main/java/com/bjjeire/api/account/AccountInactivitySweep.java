package com.bjjeire.api.account;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Storage limitation with a fair warning (research R9, FR-031). An account nobody has signed in to for
 * {@link #INACTIVE_FOR} is mailed a warning (#7033); {@link #WARNING_NOTICE} later, still with no sign-in, it is
 * deleted through the self-service path, recorded as automatic (#7034). A sign-in at any time clears the warning.
 *
 * <p>An account a feature still needs (an open sign-up, a paid order to dispatch) is skipped until that closes: the
 * {@link AccountDeletionBlockers} decide. One copy runs the sweep at a time. The warning and the deletion are each
 * claimed by a guarded update, so a second copy that starts after the lock expires still mails or deletes only once.
 * The deletion's claim removes the warning, so if the deletion then fails the account is warned again later rather than
 * deleted without notice.
 *
 * <p>While both {@code Competitions} and {@code Merch} are off the account cannot be reached (#7001), so a holder could
 * not sign in to keep it: the sweep then does nothing.
 */
@Slf4j
@Component
class AccountInactivitySweep {
    /** The owner's decision, clarification Q4 (2026-11-29). */
    static final Period INACTIVE_FOR = Period.ofYears(3);

    static final Duration WARNING_NOTICE = Duration.ofDays(30);

    private final MongoTemplate mongoTemplate;
    private final AccountDeletionBlockers blockers;
    private final AccountEraser eraser;
    private final AccountMailSender mailSender;
    private final AuditRecorder auditRecorder;
    private final Clock clock;
    private final String siteUrl;
    private final String organisationName;
    private final FeatureFlagService featureFlags;

    AccountInactivitySweep(
            MongoTemplate mongoTemplate,
            AccountDeletionBlockers blockers,
            AccountEraser eraser,
            AccountMailSender mailSender,
            AuditRecorder auditRecorder,
            Clock clock,
            BjjEireProperties properties,
            FeatureFlagService featureFlags) {
        this.mongoTemplate = mongoTemplate;
        this.blockers = blockers;
        this.eraser = eraser;
        this.mailSender = mailSender;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
        this.siteUrl = properties.publicSiteUrl();
        this.organisationName = properties.organisation().name();
        this.featureFlags = featureFlags;
    }

    /** Daily. Each account is handled on its own, so one failure never stops the rest. */
    @Scheduled(cron = "${bjj-platform.account.inactivity-sweep-cron:0 30 3 * * *}", zone = "UTC")
    @SchedulerLock(name = "accountInactivitySweep", lockAtMostFor = "PT2H")
    public void sweep() {
        if (!featureFlags.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous())
                && !featureFlags.isEnabled(FeatureFlag.MERCH, FeatureFlagContext.anonymous())) {
            return;
        }
        Instant now = clock.instant();
        int warned = 0;
        int deleted = 0;
        for (Account account : due(now)) {
            try {
                if (deleteIfStillDue(account, now)) {
                    deleted++;
                }
            } catch (RuntimeException failed) {
                log.error("Inactivity sweep could not delete account {}", account.getId(), failed);
            }
        }
        for (Account account : inactive(now)) {
            try {
                if (warnIfStillInactive(account, now)) {
                    warned++;
                }
            } catch (RuntimeException failed) {
                log.error("Inactivity sweep could not warn account {}", account.getId(), failed);
            }
        }
        if (warned > 0 || deleted > 0) {
            log.info("Inactivity sweep warned {} and deleted {} account(s)", warned, deleted);
        }
    }

    /** Not signed in since the cutoff and not yet warned. An account that never signed in counts from its creation. */
    private Criteria inactiveCriteria(Instant now) {
        Instant cutoff = now.atOffset(ZoneOffset.UTC).minus(INACTIVE_FOR).toInstant();
        return new Criteria()
                .andOperator(
                        Criteria.where("inactivityWarnedAt").is(null),
                        new Criteria()
                                .orOperator(
                                        Criteria.where("lastSignInAt").lt(cutoff),
                                        Criteria.where("lastSignInAt")
                                                .is(null)
                                                .and("createdAt")
                                                .lt(cutoff)));
    }

    private Criteria dueCriteria(Instant now) {
        return Criteria.where("inactivityWarnedAt").lte(now.minus(WARNING_NOTICE));
    }

    private List<Account> inactive(Instant now) {
        return mongoTemplate.find(Query.query(inactiveCriteria(now)), Account.class);
    }

    private List<Account> due(Instant now) {
        return mongoTemplate.find(Query.query(dueCriteria(now)), Account.class);
    }

    private boolean warnIfStillInactive(Account account, Instant now) {
        if (blockers.blocked(account.getId(), AccountDeletedBy.INACTIVITY)) {
            return false;
        }
        Account claimed = mongoTemplate.findAndModify(
                Query.query(
                        new Criteria().andOperator(Criteria.where("_id").is(account.getId()), inactiveCriteria(now))),
                Update.update("inactivityWarnedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                Account.class);
        if (claimed == null) {
            // Signed in since, or another pod warned it.
            return false;
        }
        if (claimed.getEmail() != null) {
            mailSender.send(AccountMails.inactivityWarning(
                    claimed.getEmail(), siteUrl, now.plus(WARNING_NOTICE), organisationName));
        } else {
            // The sign-in never vouched for an email, so there is nowhere to send the warning. The 30 days still run.
            log.warn("Account {} is inactive and has no verified email to warn", claimed.getId());
        }
        auditRecorder.recordAs(
                AccountDeletedBy.INACTIVITY.name(),
                AuditAction.AccountInactivityWarned,
                Account.ENTITY_NAME,
                claimed.getId(),
                null,
                1);
        return true;
    }

    private boolean deleteIfStillDue(Account account, Instant now) {
        if (blockers.blocked(account.getId(), AccountDeletedBy.INACTIVITY)) {
            return false;
        }
        // Claimed by removing the warning, only while it is still due: a sign-in since the list was read has removed it
        // already, and another pod that claimed it first leaves nothing to match.
        Account current = mongoTemplate.findAndModify(
                Query.query(new Criteria().andOperator(Criteria.where("_id").is(account.getId()), dueCriteria(now))),
                new Update().unset("inactivityWarnedAt"),
                FindAndModifyOptions.options().returnNew(false),
                Account.class);
        if (current == null) {
            return false;
        }
        eraser.erase(
                current.getIssuer(),
                current.getSubject(),
                current.getId(),
                current.getDirectoryObjectId(),
                AccountDeletedBy.INACTIVITY);
        return true;
    }
}
