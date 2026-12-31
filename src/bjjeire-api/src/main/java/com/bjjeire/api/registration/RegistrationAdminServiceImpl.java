package com.bjjeire.api.registration;

import com.bjjeire.api.account.Academy;
import com.bjjeire.api.account.AccountService;
import com.bjjeire.api.account.CompetitorContact;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionDto;
import com.bjjeire.api.competition.CompetitionService;
import com.bjjeire.api.competition.DivisionDto;
import com.bjjeire.api.organisation.LocationGuard;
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
    private final CompetitionService competitionService;
    private final AccountService accountService;
    private final RegistrationSupport support;
    private final AuditRecorder auditRecorder;
    private final ApiCache cache;
    private final UriService uriService;
    private final LocationGuard locationGuard;

    @Override
    public PagedResponse<AdminRegistrationDto> list(String competitionId, PaginationRequest paginationRequest) {
        CompetitionDto competition = competition(competitionId);
        Query query = byCompetition(competitionId);
        long total = mongoTemplate.count(query, CompetitionRegistration.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), OLDEST_FIRST));
        return PagedResponses.of(
                rows(competition, mongoTemplate.find(query, CompetitionRegistration.class)), paginationRequest, total);
    }

    @Override
    public PagedResponse<AdminRegistrationDto> listAll(
            RegistrationStatus status, PaginationRequest paginationRequest, String basePath) {
        Query query = withinReach(byStatus(status));
        long total = mongoTemplate.count(query, CompetitionRegistration.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), OLDEST_FIRST));
        List<CompetitionRegistration> registrations = mongoTemplate.find(query, CompetitionRegistration.class);
        Map<String, CompetitorContact> contacts = contacts(registrations);
        Map<String, CompetitionDto> competitions = registrations.stream()
                .map(CompetitionRegistration::getCompetitionId)
                .distinct()
                .map(competitionService::getForAdmin)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(CompetitionDto::id, Function.identity()));
        List<AdminRegistrationDto> rows = registrations.stream()
                .map(registration -> row(
                        competitions.get(registration.getCompetitionId()),
                        registration,
                        contactOf(contacts, registration)))
                .toList();
        return PagedResponses.withNavigationLinks(
                PagedResponses.of(rows, paginationRequest, total), uriService, basePath);
    }

    @Override
    public long countAwaitingPayment() {
        return mongoTemplate.count(
                withinReach(byStatus(RegistrationStatus.AWAITING_PAYMENT)), CompetitionRegistration.class);
    }

    /** Narrows a list across competitions to the staff member's locations (spec 007 #9102). */
    private Query withinReach(Query query) {
        Criteria reach = locationGuard.reachableCriteria("locationId");
        return reach == null ? query : query.addCriteria(reach);
    }

    /** The cross-competition list's filter; the overview's count uses the same one (FR-008). */
    private static Query byStatus(RegistrationStatus status) {
        return Query.query(
                status == null ? new Criteria() : Criteria.where("status").is(status));
    }

    @Override
    public String exportCsv(String competitionId) {
        CompetitionDto competition = competition(competitionId);
        List<CompetitionRegistration> all =
                mongoTemplate.find(byCompetition(competitionId).with(OLDEST_FIRST), CompetitionRegistration.class);
        return RegistrationCsv.write(rows(competition, all));
    }

    @Override
    public AdminRegistrationDto move(String competitionId, String registrationId, ChangeDivisionCommand command) {
        CompetitionDto competition = competition(competitionId);
        CompetitionRegistration registration = mongoTemplate.findById(registrationId, CompetitionRegistration.class);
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
        CompetitionRegistration moved = target.id().equals(registration.getDivisionId())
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
        if (command.targetGymId() != null) {
            throw ApiProblems.academyGymRetired("TargetGymId");
        }
        if (command.kind() == TeamKind.ACADEMY) {
            Academy academy = new Academy(command.target().trim());
            matching.and("academyKey").in(command.fromKeys());
            update.set("academy", academy).set("academyKey", TeamKeys.academyKey(academy));
        } else {
            String affiliation = command.target().trim();
            matching.and("affiliationKey").in(command.fromKeys());
            update.set("affiliation", affiliation).set("affiliationKey", TeamKeys.affiliationKey(affiliation));
        }
        long updated = mongoTemplate
                .updateMulti(Query.query(matching), update, CompetitionRegistration.class)
                .getMatchedCount();
        auditRecorder.record(AuditAction.UpdateMany, CompetitionRegistration.ENTITY_NAME, competitionId, updated);
        cache.removeByTag(ApiCache.COMPETITIONS_TAG);
        log.info(
                "{} names {} merged into \"{}\" on {} sign-up(s) of competition {}",
                command.kind(),
                command.fromKeys(),
                command.target(),
                updated,
                competitionId);
        return new TeamMergeDto((int) updated);
    }

    private CompetitionDto competition(String competitionId) {
        return competitionService.getForAdmin(competitionId).orElseThrow(ApiProblems::notFound);
    }

    private static Query byCompetition(String competitionId) {
        return Query.query(Criteria.where("competitionId").is(competitionId));
    }

    private List<AdminRegistrationDto> rows(CompetitionDto competition, List<CompetitionRegistration> registrations) {
        Map<String, CompetitorContact> contacts = contacts(registrations);
        return registrations.stream()
                .map(registration -> row(competition, registration, contactOf(contacts, registration)))
                .toList();
    }

    /**
     * The competitors' profile and contact details, or none at all for a coach or front desk: they see a sign-up's
     * name, division, academy and team only (spec 007 FR-001b, #9107). The same rows feed the CSV, so the export
     * follows.
     */
    private Map<String, CompetitorContact> contacts(List<CompetitionRegistration> registrations) {
        if (!seesPersonalDetails()) {
            return Map.of();
        }
        return accountService.findContacts(registrations.stream()
                .map(CompetitionRegistration::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    }

    private static boolean seesPersonalDetails() {
        return StaffAccess.current().map(StaffAccess::seesPersonalDetails).orElse(true);
    }

    /** Null for a sign-up with no account (deleted, or never linked); {@code Map.of()} refuses a null key. */
    private static CompetitorContact contactOf(
            Map<String, CompetitorContact> contacts, CompetitionRegistration registration) {
        return registration.getAccountId() == null ? null : contacts.get(registration.getAccountId());
    }

    /** Null when the competition is gone. */
    private static String competitionName(CompetitionDto competition) {
        return competition == null ? null : competition.name();
    }

    /** Null when the competition is gone or the division was removed. */
    private static DivisionDto division(CompetitionDto competition, CompetitionRegistration registration) {
        return competition == null
                ? null
                : RegistrationSupport.division(competition, registration.getDivisionId())
                        .orElse(null);
    }

    /** Null as well for a coach or front desk, as are the amount and the fee: money is not theirs to see (#9107). */
    private static String stripeAccount(Payment payment) {
        return payment == null || !seesPersonalDetails() ? null : payment.getStripeAccount();
    }

    private static Integer amount(Payment payment) {
        if (!seesPersonalDetails()) {
            return null;
        }
        return payment == null ? 0 : payment.getAmountCents();
    }

    private static Integer applicationFee(Payment payment) {
        if (!seesPersonalDetails()) {
            return null;
        }
        return payment == null ? 0 : payment.getApplicationFeeCents();
    }

    private static AdminRegistrationDto row(
            CompetitionDto competition, CompetitionRegistration registration, CompetitorContact contact) {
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
                amount(payment),
                payment == null ? null : payment.getStatus(),
                registration.getRefund() == null
                        ? null
                        : registration.getRefund().getStatus(),
                // Only while still unconfirmed: the webhook may arrive after the alert.
                registration.getStatus() == RegistrationStatus.AWAITING_PAYMENT
                        && payment != null
                        && payment.getUnconfirmedAlertedAt() != null,
                registration.isProfileMismatch(),
                registration.getCreatedOnUtc(),
                chargedCurrency(payment, competition),
                stripeAccount(payment),
                applicationFee(payment));
    }

    /** The fee's own currency, then the competition's, then euros when both are gone. */
    private static String chargedCurrency(Payment payment, CompetitionDto competition) {
        if (payment != null
                && payment.getCurrency() != null
                && !payment.getCurrency().isBlank()) {
            return payment.getCurrency();
        }
        if (competition != null
                && competition.currency() != null
                && !competition.currency().isBlank()) {
            return competition.currency();
        }
        return Competition.CURRENCY;
    }
}
