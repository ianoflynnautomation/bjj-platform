package com.bjjeire.api.account;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.web.ApiProblems;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** Builds the export from the account and every {@link AccountDataContributor} (research R7). */
@Service
class AccountExportServiceImpl implements AccountExportService {
    /** The default number of exports one account may make within {@link #EXPORT_WINDOW} (research R7). */
    static final int EXPORTS_PER_HOUR = 5;

    static final Duration EXPORT_WINDOW = Duration.ofHours(1);

    /** The audit actor: the holder exported their own data, named without their identity (FR-026). */
    private static final String SELF = AccountDeletedBy.SELF.name();

    private final AccountService accountService;
    private final MongoTemplate mongoTemplate;
    private final AuditInfoProvider auditInfoProvider;
    private final AuditRecorder auditRecorder;
    private final ObjectProvider<AccountDataContributor> contributors;

    /** Exports allowed per account per hour: {@link #EXPORTS_PER_HOUR} unless an acceptance stack raises it. */
    private final int exportsPerHour;

    AccountExportServiceImpl(
            AccountService accountService,
            MongoTemplate mongoTemplate,
            AuditInfoProvider auditInfoProvider,
            AuditRecorder auditRecorder,
            ObjectProvider<AccountDataContributor> contributors,
            @Value("${bjj-platform.account-export.per-hour:" + EXPORTS_PER_HOUR + "}") int exportsPerHour) {
        if (exportsPerHour < 1) {
            throw new IllegalArgumentException("bjj-platform.account-export.per-hour must be at least 1");
        }
        this.accountService = accountService;
        this.mongoTemplate = mongoTemplate;
        this.auditInfoProvider = auditInfoProvider;
        this.auditRecorder = auditRecorder;
        this.contributors = contributors;
        this.exportsPerHour = exportsPerHour;
    }

    @Override
    public AccountDataExportDto exportOwn(AccountIdentity caller) {
        Instant now = auditInfoProvider.currentInstant();
        // Refreshed from the token first, so the guest orders exported are those under the email it vouches for now.
        Optional<AccountOrderOwner> owner = accountService.findOrderOwner(caller);
        if (owner.isEmpty()) {
            // Before the first save nothing is stored: the sign-in email is all there is.
            return new AccountDataExportDto(
                    now,
                    new AccountDataExportDto.ExportedAccountDto(caller.email(), null, null, null, null, null),
                    null,
                    List.of(),
                    List.of());
        }
        String accountId = owner.get().accountId();
        refusePastTheLimit(accountId, now);
        Account account = mongoTemplate.findById(accountId, Account.class);
        if (account == null) {
            // Deleted between the lookup and this read.
            throw ApiProblems.notFound();
        }
        AccountDataSections sections = new AccountDataSections();
        contributors.orderedStream().forEach(contributor -> contributor.contribute(owner.get(), sections));
        auditRecorder.recordAs(SELF, AuditAction.AccountDataExported, Account.ENTITY_NAME, accountId, null, 1);
        return new AccountDataExportDto(
                now,
                new AccountDataExportDto.ExportedAccountDto(
                        account.getEmail(),
                        account.getFirstName(),
                        account.getLastName(),
                        account.getCreatedOnUtc(),
                        account.getLastSignInAt(),
                        account.getInactivityWarnedAt()),
                AccountMapper.toDto(account.getCompetitorDetails()),
                sections.signUps(),
                sections.orders());
    }

    /**
     * Counts the account's exports in the last hour from the audit log, which every pod shares, so the limit holds
     * across replicas and restarts. The audit write is best effort, so a lost record lets one more export through.
     */
    private void refusePastTheLimit(String accountId, Instant now) {
        Instant since = now.minus(EXPORT_WINDOW);
        Query recent = Query.query(Criteria.where("action")
                        .is(AuditAction.AccountDataExported)
                        .and("entityId")
                        .is(accountId)
                        .and("timestampUtc")
                        .gt(since))
                .with(Sort.by(Sort.Direction.ASC, "timestampUtc"));
        List<AuditLogEntry> exports = mongoTemplate.find(recent, AuditLogEntry.class);
        if (exports.size() < exportsPerHour) {
            return;
        }
        Instant oldest = exports.getFirst().getTimestampUtc();
        long retryAfter = Duration.between(now, oldest.plus(EXPORT_WINDOW)).toSeconds();
        throw ApiProblems.tooManyRequests(
                "You have downloaded your data " + exportsPerHour + " times in the last hour. Try again later.",
                retryAfter);
    }
}
