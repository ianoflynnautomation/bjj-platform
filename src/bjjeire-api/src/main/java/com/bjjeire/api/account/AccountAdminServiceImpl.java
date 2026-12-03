package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** Mongo implementation of {@link AccountAdminService}. */
@Service
class AccountAdminServiceImpl implements AccountAdminService {
    private final MongoTemplate mongoTemplate;
    private final AccountDeletionBlockers deletionBlockers;
    private final AccountEraser eraser;
    private final ObjectProvider<AccountLinkedOrders> linkedOrders;

    AccountAdminServiceImpl(
            MongoTemplate mongoTemplate,
            AccountDeletionBlockers deletionBlockers,
            AccountEraser eraser,
            ObjectProvider<AccountLinkedOrders> linkedOrders) {
        this.mongoTemplate = mongoTemplate;
        this.deletionBlockers = deletionBlockers;
        this.eraser = eraser;
        this.linkedOrders = linkedOrders;
    }

    @Override
    public AdminAccountDto findByEmail(String email) {
        // Stored lower-cased and trimmed (research R3): equality on the normalised value, never a pattern (#7030).
        String normalised = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalised.isEmpty()) {
            throw ApiProblems.notFound();
        }
        // One identity per email in the account tenant. Should two issuers hold the same email, the one in use most
        // recently is the person who wrote.
        Query query = Query.query(Criteria.where("email").is(normalised))
                .with(Sort.by(Sort.Direction.DESC, "lastSignInAt"))
                .limit(1);
        Account account = mongoTemplate.findOne(query, Account.class);
        if (account == null) {
            throw ApiProblems.notFound();
        }
        AccountOrderOwner owner = new AccountOrderOwner(account.getId(), account.getEmail());
        List<AdminAccountDto.AdminAccountOrderDto> orders = linkedOrders
                .orderedStream()
                .flatMap(source -> source.linkedTo(owner).stream())
                .toList();
        return new AdminAccountDto(
                account.getId(),
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                AccountMapper.toDto(account.getCompetitorDetails()),
                account.getCreatedOnUtc(),
                account.getLastSignInAt(),
                signUps(account.getId()),
                orders);
    }

    @Override
    public void delete(String accountId) {
        Account account = mongoTemplate.findById(accountId, Account.class);
        if (account == null) {
            throw ApiProblems.notFound();
        }
        if (deletionBlockers.blocked(accountId, AccountDeletedBy.ORGANISER)) {
            throw ApiProblems.conflict(
                    ProblemTypes.ACCOUNT_DELETION_BLOCKED,
                    "This account has a sign-up that is awaiting payment or confirmed. Cancel it before deleting the"
                            + " account.");
        }
        eraser.erase(
                account.getIssuer(),
                account.getSubject(),
                account.getId(),
                account.getDirectoryObjectId(),
                AccountDeletedBy.ORGANISER);
    }

    /**
     * The sign-ups, read by their documented fields (specs/database-contracts/competition-registration.md), as
     * {@link AccountServiceImpl} does: {@code registration} depends on this package, not the other way round.
     */
    private List<AdminAccountDto.AdminAccountSignUpDto> signUps(String accountId) {
        Query query = Query.query(Criteria.where("accountId").in(AccountServiceImpl.accountIds(accountId)))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"));
        query.fields().include("_id", "competitionId", "status");
        List<Document> documents =
                mongoTemplate.find(query, Document.class, AccountServiceImpl.REGISTRATION_COLLECTION);
        List<String> competitionIds = documents.stream()
                .map(document -> document.get("competitionId"))
                .filter(java.util.Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .toList();
        Map<String, BjjEireCompetition> competitions = competitionIds.isEmpty()
                ? Map.of()
                : mongoTemplate
                        .find(Query.query(Criteria.where("_id").in(competitionIds)), BjjEireCompetition.class)
                        .stream()
                        .collect(Collectors.toMap(BjjEireCompetition::getId, Function.identity()));
        return documents.stream()
                .map(document -> {
                    String competitionId = document.get("competitionId") == null
                            ? null
                            : String.valueOf(document.get("competitionId"));
                    BjjEireCompetition competition = competitionId == null ? null : competitions.get(competitionId);
                    return new AdminAccountDto.AdminAccountSignUpDto(
                            AccountServiceImpl.hex(document.get("_id")),
                            competitionId,
                            competition == null ? null : competition.getName(),
                            competition == null ? null : competition.getDate(),
                            document.getString("status"));
                })
                .toList();
    }
}
