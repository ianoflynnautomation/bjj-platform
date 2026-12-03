package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountDataContributor;
import com.bjjeire.api.account.AccountDataExportDto;
import com.bjjeire.api.account.AccountDataSections;
import com.bjjeire.api.account.AccountOrderOwner;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionStatus;
import com.bjjeire.api.bjjeirecompetition.Division;
import com.bjjeire.api.bjjeirecompetition.DivisionResult;
import com.bjjeire.api.bjjeirecompetition.Medal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * The account's competition sign-ups for its data export (accounts #7028): each with its division, payment, refund and
 * the medal it won. Leaves out what is not the holder's (#7029): the rest of the division and its podium, the Stripe
 * ids and page, the refund's failure note and who recorded a result.
 */
@Component
@RequiredArgsConstructor
class RegistrationDataContributor implements AccountDataContributor {
    private final MongoTemplate mongoTemplate;

    @Override
    public void contribute(AccountOrderOwner owner, AccountDataSections sections) {
        String accountId = owner.accountId();
        // Stored as a string; an ObjectId is matched too, as the deletion blocker does.
        List<Object> ids =
                ObjectId.isValid(accountId) ? List.of(accountId, new ObjectId(accountId)) : List.of(accountId);
        Query query = Query.query(Criteria.where("accountId").in(ids)).with(Sort.by(Sort.Direction.DESC, "createdAt"));
        List<BjjEireCompetitionRegistration> signUps =
                mongoTemplate.find(query, Document.class, BjjEireCompetitionRegistration.ENTITY_NAME).stream()
                        .map(document ->
                                mongoTemplate.getConverter().read(BjjEireCompetitionRegistration.class, document))
                        .toList();
        if (signUps.isEmpty()) {
            return;
        }
        List<String> competitionIds = signUps.stream()
                .map(BjjEireCompetitionRegistration::getCompetitionId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, BjjEireCompetition> competitions =
                mongoTemplate
                        .find(Query.query(Criteria.where("_id").in(competitionIds)), BjjEireCompetition.class)
                        .stream()
                        .collect(Collectors.toMap(BjjEireCompetition::getId, Function.identity()));
        sections.addSignUps(signUps.stream()
                .map(signUp -> toExport(signUp, competitions.get(signUp.getCompetitionId())))
                .toList());
    }

    private static AccountDataExportDto.ExportedSignUpDto toExport(
            BjjEireCompetitionRegistration signUp, BjjEireCompetition competition) {
        Division division = competition == null || competition.getDivisions() == null
                ? null
                : competition.getDivisions().stream()
                        .filter(candidate -> Objects.equals(candidate.getId(), signUp.getDivisionId()))
                        .findFirst()
                        .orElse(null);
        Payment payment = signUp.getPayment();
        Refund refund = signUp.getRefund();
        return new AccountDataExportDto.ExportedSignUpDto(
                signUp.getId(),
                signUp.getCompetitionId(),
                competition == null ? null : competition.getName(),
                competition == null ? null : competition.getDate(),
                division == null
                        ? null
                        : new AccountDataExportDto.ExportedDivisionDto(
                                division.getDiscipline(),
                                division.getGender(),
                                division.getAgeCategory(),
                                division.getBelt(),
                                division.getWeightClass()),
                signUp.getStatus() == null ? null : signUp.getStatus().name(),
                signUp.getDisplayName(),
                signUp.getAcademy(),
                signUp.getAffiliation(),
                signUp.getCreatedOnUtc(),
                signUp.getAcceptedPublicListingAt(),
                signUp.getAcceptedTermsAt(),
                signUp.getCancelledAt(),
                signUp.getCancelledBy(),
                payment == null
                        ? null
                        : new AccountDataExportDto.ExportedPaymentDto(
                                payment.getAmountCents(),
                                payment.getCurrency(),
                                payment.getStatus() == null
                                        ? null
                                        : payment.getStatus().name(),
                                payment.getPaidAt()),
                refund == null
                        ? null
                        : new AccountDataExportDto.ExportedRefundDto(
                                refund.getAmountCents(),
                                refund.getStatus() == null
                                        ? null
                                        : refund.getStatus().name(),
                                refund.getRequestedAt(),
                                refund.getCompletedAt()),
                medal(signUp.getId(), competition, division));
    }

    /** The medal a result names this sign-up for, counted only where the public sees it (FR-039). */
    private static Medal medal(String signUpId, BjjEireCompetition competition, Division division) {
        if (competition == null
                || division == null
                || division.getResult() == null
                || !BjjEireCompetitionStatus.PUBLIC.contains(competition.getStatus())) {
            return null;
        }
        DivisionResult result = division.getResult();
        if (Objects.equals(result.getGoldRegistrationId(), signUpId)) {
            return Medal.GOLD;
        }
        if (Objects.equals(result.getSilverRegistrationId(), signUpId)) {
            return Medal.SILVER;
        }
        if (result.getBronzeRegistrationIds() != null
                && result.getBronzeRegistrationIds().contains(signUpId)) {
            return Medal.BRONZE;
        }
        return null;
    }
}
