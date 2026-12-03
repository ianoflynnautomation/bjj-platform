package com.bjjeire.api.account;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.bjjeirecompetition.CompetitionMedals;
import com.bjjeire.api.bjjeirecompetition.ResultService;
import com.bjjeire.api.gym.Gym;
import com.bjjeire.api.gym.GymStatus;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

/** Mongo implementation of {@link AccountService}. */
@Slf4j
@Service
public class AccountServiceImpl implements AccountService {
    /**
     * The sign-up collection, read by its documented fields (specs/database-contracts/competition-registration.md) so
     * this package does not depend on {@code registration}, which depends on it. Must match
     * {@code BjjEireCompetitionRegistration.ENTITY_NAME}.
     */
    static final String REGISTRATION_COLLECTION = "BjjEireCompetitionRegistration";

    /** How old the stored last sign-in may be before a request writes it again (research R9). */
    static final Duration SIGN_IN_RESOLUTION = Duration.ofDays(1);

    private final MongoTemplate mongoTemplate;
    private final AuditInfoProvider auditInfoProvider;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final ResultService resultService;
    private final TransactionOperations transactions;
    private final AccountDeletionBlockers deletionBlockers;
    private final AccountEraser eraser;

    AccountServiceImpl(
            MongoTemplate mongoTemplate,
            AuditInfoProvider auditInfoProvider,
            AuditRecorder auditRecorder,
            ApplicationEventPublisher events,
            ResultService resultService,
            TransactionOperations transactions,
            AccountDeletionBlockers deletionBlockers,
            AccountEraser eraser) {
        this.mongoTemplate = mongoTemplate;
        this.auditInfoProvider = auditInfoProvider;
        this.auditRecorder = auditRecorder;
        this.events = events;
        this.resultService = resultService;
        this.transactions = transactions;
        this.deletionBlockers = deletionBlockers;
        this.eraser = eraser;
    }

    @Override
    public AccountDto getOwn(AccountIdentity caller) {
        Account account = findRefreshed(caller);
        return account == null ? AccountDto.unsaved(caller.email()) : AccountMapper.toDto(account);
    }

    @Override
    public AccountDto saveOwn(AccountIdentity caller, SaveAccountCommand command) {
        Instant now = auditInfoProvider.currentInstant();
        String user = auditInfoProvider.currentUser();
        Update update = new Update()
                .set("email", caller.email())
                .set("firstName", command.firstName().trim())
                .set("lastName", command.lastName().trim())
                .set("updatedAt", now)
                .set("updatedBy", user)
                .set("directoryObjectId", caller.objectId())
                // A save is a sign-in (research R9).
                .set("lastSignInAt", now)
                .unset("inactivityWarnedAt")
                .setOnInsert("issuer", caller.issuer())
                .setOnInsert("subject", caller.subject())
                .setOnInsert("createdAt", now)
                .setOnInsert("createdBy", user);
        // Absent competitor details are left as stored: a basic-details save never erases them (research R11).
        if (command.competitorDetails() != null) {
            update.set("competitorDetails", competitorDetails(caller, command.competitorDetails()));
        }

        Account before;
        try {
            before = upsert(caller, update);
        } catch (DuplicateKeyException raced) {
            // Two first saves raced and the unique index let one insert through; the other now updates it.
            before = upsert(caller, update);
        }
        if (isRevoked(caller)) {
            // The account was deleted while this save was in flight. Undo it, so no profile outlives the deletion.
            mongoTemplate.remove(identityQuery(caller), Account.class);
            throw accountDeleted();
        }
        Account saved = find(caller);
        if (saved == null) {
            // Removed by a delete between the save and this read: the account is gone.
            throw accountDeleted();
        }
        auditRecorder.record(
                before == null ? AuditAction.Create : AuditAction.Update, Account.ENTITY_NAME, saved.getId(), 1);
        // In a transaction of its own, so the event publication registry stores it before the listener runs and keeps
        // it until the listener completes (ADR-0017). The save above is not part of it: its duplicate-key retry cannot
        // run inside a MongoDB transaction, which a failed write aborts.
        transactions.executeWithoutResult(status -> events.publishEvent(new AccountSaved(saved.getId())));
        return AccountMapper.toDto(saved);
    }

    @Override
    public Optional<SignUpProfile> findSignUpProfile(AccountIdentity caller) {
        return Optional.ofNullable(findRefreshed(caller)).map(SignUpProfile::of);
    }

    @Override
    public Optional<SignUpProfile> findSignUpProfileById(String accountId) {
        return Optional.ofNullable(mongoTemplate.findById(accountId, Account.class))
                .map(SignUpProfile::of);
    }

    @Override
    public java.util.Map<String, CompetitorContact> findContacts(java.util.Collection<String> accountIds) {
        if (accountIds.isEmpty()) {
            return java.util.Map.of();
        }
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(accountIds)), Account.class).stream()
                .collect(java.util.stream.Collectors.toMap(Account::getId, account -> {
                    CompetitorDetails details = account.getCompetitorDetails();
                    return details == null
                            ? new CompetitorContact(account.getId(), account.getEmail(), null, null, null, null)
                            : new CompetitorContact(
                                    account.getId(),
                                    account.getEmail(),
                                    details.phone(),
                                    details.dateOfBirth(),
                                    details.gender(),
                                    details.belt());
                }));
    }

    @Override
    public Optional<String> findId(AccountIdentity caller) {
        return Optional.ofNullable(find(caller)).map(Account::getId);
    }

    @Override
    public Optional<AccountOrderOwner> findOrderOwner(AccountIdentity caller) {
        return Optional.ofNullable(findRefreshed(caller))
                .map(account -> new AccountOrderOwner(account.getId(), account.getEmail()));
    }

    @Override
    public Optional<String> findEmail(String accountId) {
        return Optional.ofNullable(mongoTemplate.findById(accountId, Account.class))
                .map(Account::getEmail);
    }

    @Override
    public CompetitorHistoryDto getOwnHistory(AccountIdentity caller) {
        Account account = findRefreshed(caller);
        if (account == null) {
            return CompetitorHistoryDto.empty();
        }
        // Entered means confirmed: a cancelled, expired or unpaid sign-up never competed (FR-039).
        Query query = Query.query(Criteria.where("accountId")
                .in(accountIds(account.getId()))
                .and("status")
                .is("CONFIRMED"));
        query.fields().include("_id", "competitionId");
        List<ResultService.SignUpRef> signUps =
                mongoTemplate.find(query, Document.class, REGISTRATION_COLLECTION).stream()
                        .map(document -> new ResultService.SignUpRef(
                                document.getString("competitionId"), hex(document.get("_id"))))
                        .toList();
        List<CompetitionMedals> medals = resultService.medalsFor(signUps);
        return new CompetitorHistoryDto(
                medals.stream().mapToInt(CompetitionMedals::gold).sum(),
                medals.stream().mapToInt(CompetitionMedals::silver).sum(),
                medals.stream().mapToInt(CompetitionMedals::bronze).sum(),
                medals.stream()
                        .map(entry -> new CompetitorHistoryDto.CompetitionMedalsDto(
                                entry.competitionId(),
                                entry.slug(),
                                entry.name(),
                                entry.date(),
                                entry.gold(),
                                entry.silver(),
                                entry.bronze()))
                        .toList());
    }

    @Override
    public void deleteOwn(AccountIdentity caller) {
        // Refreshed first, so the orders released are those under the email the sign-in vouches for now (#7023).
        Account account = findRefreshed(caller);
        if (account != null && deletionBlockers.blocked(account.getId(), AccountDeletedBy.SELF)) {
            throw ApiProblems.conflict(
                    ProblemTypes.ACCOUNT_DELETION_BLOCKED,
                    "You have a sign-up that is awaiting payment or confirmed. Cancel it before deleting your account.");
        }
        eraser.erase(
                caller.issuer(),
                caller.subject(),
                account == null ? null : account.getId(),
                caller.objectId(),
                AccountDeletedBy.SELF);
    }

    private boolean isRevoked(AccountIdentity caller) {
        return new MongoRevokedAccounts(mongoTemplate).isRevoked(caller.issuer(), caller.subject(), caller.issuedAt());
    }

    private static ResponseStatusException accountDeleted() {
        AccountDeletedException exception = new AccountDeletedException();
        exception.setType(ProblemTypes.UNAUTHORIZED);
        exception.setTitle("Unauthorized");
        return exception;
    }

    /** A 401 carrying {@code WWW-Authenticate: Bearer}, like every other 401 the API sends. */
    private static final class AccountDeletedException extends ResponseStatusException {
        private static final long serialVersionUID = 1L;

        AccountDeletedException() {
            super(HttpStatus.UNAUTHORIZED, "This account has been deleted.");
        }

        @Override
        public org.springframework.http.HttpHeaders getHeaders() {
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.set(org.springframework.http.HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            return headers;
        }
    }

    private Account upsert(AccountIdentity caller, Update update) {
        return mongoTemplate.findAndModify(
                identityQuery(caller),
                update,
                FindAndModifyOptions.options().upsert(true).returnNew(false),
                Account.class);
    }

    private Account find(AccountIdentity caller) {
        return mongoTemplate.findOne(identityQuery(caller), Account.class);
    }

    /**
     * The caller's account with its email brought up to the token's claim (research R3). The claim is the only source
     * of the email: once the sign-in vouches for another address, or for none, the stored one follows (#7013, #7015).
     */
    private Account findRefreshed(AccountIdentity caller) {
        Account account = find(caller);
        if (account == null) {
            return null;
        }
        Update update = new Update();
        if (!Objects.equals(account.getEmail(), caller.email())) {
            update.set("email", caller.email());
            account.setEmail(caller.email());
        }
        if (caller.objectId() != null && !caller.objectId().equals(account.getDirectoryObjectId())) {
            update.set("directoryObjectId", caller.objectId());
            account.setDirectoryObjectId(caller.objectId());
        }
        // A sign-in: written at most once a day, and it cancels an inactivity warning (research R9, #7033).
        Instant now = auditInfoProvider.currentInstant();
        if (account.getLastSignInAt() == null
                || account.getLastSignInAt().isBefore(now.minus(SIGN_IN_RESOLUTION))
                || account.getInactivityWarnedAt() != null) {
            update.set("lastSignInAt", now).unset("inactivityWarnedAt");
            account.setLastSignInAt(now);
            account.setInactivityWarnedAt(null);
        }
        if (!update.getUpdateObject().isEmpty()) {
            mongoTemplate.updateFirst(Query.query(Criteria.where("_id").is(account.getId())), update, Account.class);
        }
        return account;
    }

    /** Sign-ups store the link as a string; an ObjectId is matched too, so a lookup never misses one. */
    private static List<Object> accountIds(String accountId) {
        return ObjectId.isValid(accountId) ? List.of(accountId, new ObjectId(accountId)) : List.of(accountId);
    }

    private static String hex(Object id) {
        return id instanceof ObjectId objectId ? objectId.toHexString() : String.valueOf(id);
    }

    private CompetitorDetails competitorDetails(AccountIdentity caller, SaveCompetitorDetailsCommand command) {
        return new CompetitorDetails(
                blankToNull(command.middleName()),
                command.nationality(),
                command.dateOfBirth(),
                command.gender(),
                command.belt(),
                resolveAcademy(caller, command.academy()),
                blankToNull(command.affiliation()),
                blankToNull(command.phone()),
                trimmed(command.address()));
    }

    private Academy resolveAcademy(AccountIdentity caller, SaveCompetitorDetailsCommand.AcademyChoice choice) {
        if (choice == null) {
            return null;
        }
        if (choice.gymId() != null) {
            Gym gym = mongoTemplate.findById(choice.gymId(), Gym.class);
            if (gym == null || gym.getStatus() != GymStatus.Active) {
                // A gym chosen while it was listed stays, so leaving the directory does not block later saves.
                Account existing = find(caller);
                Academy kept = existing == null || existing.getCompetitorDetails() == null
                        ? null
                        : existing.getCompetitorDetails().academy();
                if (kept != null && choice.gymId().equals(kept.gymId())) {
                    return kept;
                }
                throw ApiProblems.validation(
                        "CompetitorDetails.Academy.GymId",
                        "There is no gym with this id in the directory.",
                        "UNKNOWN_GYM");
            }
            return new Academy(gym.getId(), gym.getName());
        }
        return new Academy(null, choice.name().trim());
    }

    private static Query identityQuery(AccountIdentity caller) {
        return Query.query(
                Criteria.where("issuer").is(caller.issuer()).and("subject").is(caller.subject()));
    }

    private static PostalAddress trimmed(PostalAddress address) {
        if (address == null) {
            return null;
        }
        PostalAddress result = new PostalAddress(
                blankToNull(address.street()),
                blankToNull(address.postcode()),
                blankToNull(address.city()),
                blankToNull(address.region()),
                blankToNull(address.country()));
        boolean empty = result.street() == null
                && result.postcode() == null
                && result.city() == null
                && result.region() == null
                && result.country() == null;
        return empty ? null : result;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
