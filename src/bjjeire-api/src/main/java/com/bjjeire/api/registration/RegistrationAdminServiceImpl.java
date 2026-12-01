package com.bjjeire.api.registration;

import com.bjjeire.api.account.Academy;
import com.bjjeire.api.account.AccountService;
import com.bjjeire.api.account.CompetitorContact;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionDto;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetitionService;
import com.bjjeire.api.bjjeirecompetition.DivisionDto;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.gym.Gym;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** Mongo implementation of {@link RegistrationAdminService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationAdminServiceImpl implements RegistrationAdminService {
    private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("_id"));

    private final MongoTemplate mongoTemplate;
    private final BjjEireCompetitionService bjjEireCompetitionService;
    private final AccountService accountService;
    private final RegistrationSupport support;
    private final AuditRecorder auditRecorder;
    private final ApiCache cache;
    private final UriService uriService;

    @Override
    public PagedResponse<AdminRegistrationDto> list(String competitionId, PaginationRequest paginationRequest) {
        BjjEireCompetitionDto competition = competition(competitionId);
        Query query = byBjjEireCompetition(competitionId);
        long total = mongoTemplate.count(query, BjjEireCompetitionRegistration.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), OLDEST_FIRST));
        return PagedResponses.of(
                rows(competition, mongoTemplate.find(query, BjjEireCompetitionRegistration.class)),
                paginationRequest,
                total);
    }

    @Override
    public PagedResponse<AdminRegistrationDto> listAll(
            RegistrationStatus status, PaginationRequest paginationRequest, String basePath) {
        Query query = byStatus(status);
        long total = mongoTemplate.count(query, BjjEireCompetitionRegistration.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), OLDEST_FIRST));
        List<BjjEireCompetitionRegistration> registrations =
                mongoTemplate.find(query, BjjEireCompetitionRegistration.class);
        Map<String, CompetitorContact> contacts = contacts(registrations);
        Map<String, BjjEireCompetitionDto> competitions = registrations.stream()
                .map(BjjEireCompetitionRegistration::getCompetitionId)
                .distinct()
                .map(bjjEireCompetitionService::getForAdmin)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(BjjEireCompetitionDto::id, Function.identity()));
        List<AdminRegistrationDto> rows = registrations.stream()
                .map(registration -> row(
                        competitions.get(registration.getCompetitionId()),
                        registration,
                        contacts.get(registration.getAccountId())))
                .toList();
        return PagedResponses.withNavigationLinks(
                PagedResponses.of(rows, paginationRequest, total), uriService, basePath);
    }

    @Override
    public long countAwaitingPayment() {
        return mongoTemplate.count(byStatus(RegistrationStatus.AWAITING_PAYMENT), BjjEireCompetitionRegistration.class);
    }

    /** The cross-competition list's filter; the overview's count uses the same one (FR-008). */
    private static Query byStatus(RegistrationStatus status) {
        return Query.query(
                status == null ? new Criteria() : Criteria.where("status").is(status));
    }

    @Override
    public String exportCsv(String competitionId) {
        BjjEireCompetitionDto competition = competition(competitionId);
        List<BjjEireCompetitionRegistration> all = mongoTemplate.find(
                byBjjEireCompetition(competitionId).with(OLDEST_FIRST), BjjEireCompetitionRegistration.class);
        return RegistrationCsv.write(rows(competition, all));
    }

    @Override
    public AdminRegistrationDto move(String competitionId, String registrationId, ChangeDivisionCommand command) {
        BjjEireCompetitionDto competition = competition(competitionId);
        BjjEireCompetitionRegistration registration =
                mongoTemplate.findById(registrationId, BjjEireCompetitionRegistration.class);
        if (registration == null || !competitionId.equals(registration.getCompetitionId())) {
            throw ApiProblems.notFound();
        }
        DivisionDto target =
                RegistrationSupport.division(competition, command.divisionId()).orElseThrow(ApiProblems::notFound);
        if (registration.getStatus() != RegistrationStatus.CONFIRMED) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Only a confirmed sign-up can be moved.");
        }
        support.refuseIfMedallist(registration);
        CompetitorContact contact = registration.getAccountId() == null
                ? null
                : accountService
                        .findContacts(List.of(registration.getAccountId()))
                        .get(registration.getAccountId());
        boolean mismatch = contact != null && (contact.gender() != target.gender() || contact.belt() != target.belt());
        BjjEireCompetitionRegistration moved = target.id().equals(registration.getDivisionId())
                ? registration
                : support.move(registration, target.id(), mismatch);
        log.info("Sign-up {} moved by the organiser to division {}", registrationId, target.id());
        return rows(competition, List.of(moved)).getFirst();
    }

    @Override
    public TeamMergeDto mergeTeams(String competitionId, MergeTeamsCommand command) {
        competition(competitionId);
        Criteria matching = Criteria.where("competitionId").is(competitionId);
        Update update = support.audited(new Update());
        if (command.kind() == TeamKind.ACADEMY) {
            if (command.targetGymId() != null && mongoTemplate.findById(command.targetGymId(), Gym.class) == null) {
                throw ApiProblems.validation(
                        "TargetGymId", "There is no gym with this id in the directory.", "UNKNOWN_GYM");
            }
            Academy academy =
                    new Academy(command.targetGymId(), command.target().trim());
            matching.and("academyKey").in(command.fromKeys());
            update.set("academy", academy).set("academyKey", TeamKeys.academyKey(academy));
        } else {
            if (command.targetGymId() != null) {
                throw ApiProblems.validation(
                        "TargetGymId", "An affiliation is not a directory gym.", "GYM_NOT_ALLOWED");
            }
            String affiliation = command.target().trim();
            matching.and("affiliationKey").in(command.fromKeys());
            update.set("affiliation", affiliation).set("affiliationKey", TeamKeys.affiliationKey(affiliation));
        }
        long updated = mongoTemplate
                .updateMulti(Query.query(matching), update, BjjEireCompetitionRegistration.class)
                .getMatchedCount();
        auditRecorder.record(
                AuditAction.UpdateMany, BjjEireCompetitionRegistration.ENTITY_NAME, competitionId, updated);
        cache.removeByTag(ApiCache.BJJEIRE_COMPETITIONS_TAG);
        log.info(
                "{} names {} merged into \"{}\" on {} sign-up(s) of competition {}",
                command.kind(),
                command.fromKeys(),
                command.target(),
                updated,
                competitionId);
        return new TeamMergeDto((int) updated);
    }

    private BjjEireCompetitionDto competition(String competitionId) {
        return bjjEireCompetitionService.getForAdmin(competitionId).orElseThrow(ApiProblems::notFound);
    }

    private static Query byBjjEireCompetition(String competitionId) {
        return Query.query(Criteria.where("competitionId").is(competitionId));
    }

    private List<AdminRegistrationDto> rows(
            BjjEireCompetitionDto competition, List<BjjEireCompetitionRegistration> registrations) {
        Map<String, CompetitorContact> contacts = contacts(registrations);
        return registrations.stream()
                .map(registration -> row(competition, registration, contacts.get(registration.getAccountId())))
                .toList();
    }

    private Map<String, CompetitorContact> contacts(List<BjjEireCompetitionRegistration> registrations) {
        return accountService.findContacts(registrations.stream()
                .map(BjjEireCompetitionRegistration::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    }

    /** Null when the competition is gone. */
    private static String competitionName(BjjEireCompetitionDto competition) {
        return competition == null ? null : competition.name();
    }

    /** Null when the competition is gone or the division was removed. */
    private static DivisionDto division(
            BjjEireCompetitionDto competition, BjjEireCompetitionRegistration registration) {
        return competition == null
                ? null
                : RegistrationSupport.division(competition, registration.getDivisionId())
                        .orElse(null);
    }

    private static AdminRegistrationDto row(
            BjjEireCompetitionDto competition, BjjEireCompetitionRegistration registration, CompetitorContact contact) {
        Payment payment = registration.getPayment();
        return new AdminRegistrationDto(
                registration.getId(),
                registration.getCompetitionId(),
                competitionName(competition),
                registration.getDisplayName(),
                contact == null ? null : contact.email(),
                contact == null ? null : contact.phone(),
                contact == null ? null : contact.dateOfBirth(),
                contact == null ? null : contact.gender(),
                contact == null ? null : contact.belt(),
                registration.getAcademy() == null
                        ? null
                        : registration.getAcademy().name(),
                registration.getAffiliation(),
                registration.getAcademyKey(),
                registration.getAffiliationKey(),
                division(competition, registration),
                registration.getStatus(),
                payment == null ? 0 : payment.getAmountCents(),
                payment == null ? null : payment.getStatus(),
                registration.getRefund() == null
                        ? null
                        : registration.getRefund().getStatus(),
                // Only while still unconfirmed: the webhook may arrive after the alert.
                registration.getStatus() == RegistrationStatus.AWAITING_PAYMENT
                        && payment != null
                        && payment.getUnconfirmedAlertedAt() != null,
                registration.isProfileMismatch(),
                registration.getCreatedOnUtc());
    }
}
