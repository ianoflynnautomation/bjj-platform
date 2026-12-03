package com.bjjeire.api.account;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The one deletion path (research R6), whoever deletes: the holder (#7022), the organiser (#7031) or the inactivity
 * sweep (#7034). The caller has already asked the {@link AccountDeletionBlockers}.
 */
@Slf4j
@Component
class AccountEraser {
    private final MongoTemplate mongoTemplate;
    private final AuditInfoProvider auditInfoProvider;
    private final AuditRecorder auditRecorder;
    private final IdentityDirectory identityDirectory;
    private final ApplicationEventPublisher events;
    private final Counter directoryFailures;

    AccountEraser(
            MongoTemplate mongoTemplate,
            AuditInfoProvider auditInfoProvider,
            AuditRecorder auditRecorder,
            IdentityDirectory identityDirectory,
            ApplicationEventPublisher events,
            MeterRegistry meterRegistry) {
        this.mongoTemplate = mongoTemplate;
        this.auditInfoProvider = auditInfoProvider;
        this.auditRecorder = auditRecorder;
        this.identityDirectory = identityDirectory;
        this.events = events;
        this.directoryFailures = Counter.builder("account.identity.deletion.failures")
                .description("Account deletions whose sign-in identity is still in the external tenant")
                .register(meterRegistry);
    }

    /**
     * Erases an account and ends its sign-in.
     *
     * @param issuer with {@code subject}, the identity to refuse from now on
     * @param accountId the stored account, or null when the identity never saved one
     * @param directoryObjectId the person's id in the tenant, to remove them there
     * @param deletedBy who deletes it
     */
    void erase(String issuer, String subject, String accountId, String directoryObjectId, AccountDeletedBy deletedBy) {
        if (accountId != null) {
            // Before anything is erased: the listeners read the account, and if one fails the account is untouched and
            // the deletion can be retried.
            events.publishEvent(new AccountDeleting(accountId, deletedBy));
        }

        // First stop the identity at the API, so nothing it sends from here on is accepted.
        DeletedAccount tombstone = revoke(issuer, subject, deletedBy);
        // By identity, not by id: a first save that raced this delete is removed too. Any save after this point finds
        // the tombstone and undoes itself.
        mongoTemplate.remove(identityQuery(issuer, subject), Account.class);
        auditRecorder.recordAs(deletedBy.name(), AuditAction.AccountDeleted, Account.ENTITY_NAME, accountId, null, 1);

        try {
            identityDirectory.deleteUser(directoryObjectId);
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(tombstone.getId())),
                    Update.update("directoryDeleted", true),
                    DeletedAccount.class);
        } catch (IdentityDirectory.IdentityDirectoryException failed) {
            // The account is gone and its tokens are refused; the identity has to be removed from the tenant by hand.
            directoryFailures.increment();
            log.error(
                    "Account {} deleted, but its sign-in identity is still in the external tenant: {}",
                    tombstone.getId(),
                    failed.getMessage());
        }
    }

    private DeletedAccount revoke(String issuer, String subject, AccountDeletedBy deletedBy) {
        Update update = new Update()
                .setOnInsert("issuer", issuer)
                .setOnInsert("subject", subject)
                // Set on every deletion: someone who signed up again and deletes again ends the new sessions too.
                .set("deletedAt", auditInfoProvider.currentInstant())
                .set("deletedBy", deletedBy)
                .set("directoryDeleted", false);
        FindAndModifyOptions options =
                FindAndModifyOptions.options().upsert(true).returnNew(true);
        Query query = identityQuery(issuer, subject);
        try {
            return mongoTemplate.findAndModify(query, update, options, DeletedAccount.class);
        } catch (DuplicateKeyException raced) {
            return mongoTemplate.findAndModify(query, update, options, DeletedAccount.class);
        }
    }

    static Query identityQuery(String issuer, String subject) {
        return Query.query(Criteria.where("issuer").is(issuer).and("subject").is(subject));
    }
}
