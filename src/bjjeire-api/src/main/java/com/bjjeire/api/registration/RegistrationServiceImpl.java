package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.account.AccountService;
import com.bjjeire.api.account.SignUpProfile;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.competition.CompetitionDto;
import com.bjjeire.api.competition.CompetitionService;
import com.bjjeire.api.competition.DivisionDto;
import com.bjjeire.api.competition.RegistrationState;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.organisation.PaymentAccounts;
import com.bjjeire.api.registration.PaymentGateway.CheckoutRequest;
import com.bjjeire.api.registration.PaymentGateway.CheckoutSession;
import com.bjjeire.api.registration.PaymentGateway.CheckoutStatus;
import com.bjjeire.api.registration.PaymentGateway.PaymentGatewayException;
import com.bjjeire.api.registration.PaymentGateway.RefundRequest;
import com.bjjeire.api.registration.PaymentGateway.RefundResult;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Mongo and Stripe implementation of {@link RegistrationService}. */
@Slf4j
@Service
public class RegistrationServiceImpl implements RegistrationService {
    private static final int SWEEP_BATCH = 200;
    static final String REFUND_FAILURE_METRIC = RegistrationMetrics.REFUND_FAILED;
    static final String UNCONFIRMED_PAYMENT_METRIC = RegistrationMetrics.PAYMENT_UNCONFIRMED;
    private static final Duration UNKNOWN_STATE_ALERT_AFTER = Duration.ofHours(24);

    private static final String UNPAID_SLOT_INDEX = "ux_registration_account_unpaid_slot";

    private final MongoTemplate mongoTemplate;
    private final CompetitionService competitionService;
    private final AccountService accountService;
    private final PaymentGateway paymentGateway;
    private final RegistrationSupport support;
    private final AuditInfoProvider auditInfoProvider;
    private final Clock clock;
    private final Duration hold;
    private final String siteUrl;
    private final RegistrationMetrics metrics;
    private final PaymentAccounts paymentAccounts;

    public RegistrationServiceImpl(
            MongoTemplate mongoTemplate,
            CompetitionService competitionService,
            AccountService accountService,
            PaymentGateway paymentGateway,
            RegistrationSupport support,
            AuditInfoProvider auditInfoProvider,
            Clock clock,
            BjjEireProperties properties,
            RegistrationMetrics metrics,
            PaymentAccounts paymentAccounts) {
        this.mongoTemplate = mongoTemplate;
        this.competitionService = competitionService;
        this.accountService = accountService;
        this.paymentGateway = paymentGateway;
        this.support = support;
        this.auditInfoProvider = auditInfoProvider;
        this.clock = clock;
        this.hold = properties.registration().hold();
        this.siteUrl = properties.publicSiteUrl();
        this.metrics = metrics;
        this.paymentAccounts = paymentAccounts;
    }

    // ---- Sign-up --------------------------------------------------------------------------------------------------

    @Override
    public List<DivisionDto> getEligibleDivisions(AccountIdentity caller, String competitionId) {
        CompetitionDto competition =
                competitionService.getPublicById(competitionId).orElseThrow(ApiProblems::notFound);
        RegistrationState state = competition.registrationState();
        if (state != RegistrationState.OPEN && state != RegistrationState.FULL) {
            // A closed competition, or one not open yet, offers no division at all.
            throw ApiProblems.conflict(
                    ProblemTypes.REGISTRATION_NOT_OPEN, "Registration for this competition is not open.");
        }
        SignUpProfile profile = accountService
                .findSignUpProfile(caller)
                .filter(SignUpProfile::profileComplete)
                .orElseThrow(Eligibility::profileIncomplete);
        if (!Eligibility.isAdultOn(profile.dateOfBirth(), competition.date())) {
            throw Eligibility.underEighteen();
        }
        return Eligibility.eligibleDivisions(
                profile.gender(), profile.belt(), profile.dateOfBirth(), competition.divisions(), competition.date());
    }

    @Override
    public RegistrationCheckoutDto create(AccountIdentity caller, CreateRegistrationCommand command) {
        CompetitionDto competition =
                competitionService.getPublicById(command.competitionId()).orElseThrow(ApiProblems::notFound);
        DivisionDto division =
                RegistrationSupport.division(competition, command.divisionId()).orElseThrow(ApiProblems::notFound);
        RegistrationState state = competition.registrationState();
        if (state != RegistrationState.OPEN && state != RegistrationState.FULL) {
            throw ApiProblems.conflict(
                    ProblemTypes.REGISTRATION_NOT_OPEN, "Registration for this competition is not open.");
        }

        SignUpProfile profile = accountService
                .findSignUpProfile(caller)
                .filter(SignUpProfile::profileComplete)
                .orElseThrow(Eligibility::profileIncomplete);
        if (!Eligibility.isAdultOn(profile.dateOfBirth(), competition.date())) {
            throw Eligibility.underEighteen();
        }
        if (!Eligibility.isEligible(
                profile.gender(), profile.belt(), profile.dateOfBirth(), division, competition.date())) {
            throw ApiProblems.conflict(
                    ProblemTypes.NOT_ELIGIBLE,
                    "This division is not open to you: it is for another gender or belt, or an older age category.");
        }
        if (state == RegistrationState.FULL) {
            throw full();
        }
        if (hasActive(profile.accountId(), competition.id(), division.id())) {
            throw alreadyRegistered();
        }
        if (unpaidCount(profile.accountId(), competition.id()) >= RegistrationRules.MAX_UNPAID_PER_COMPETITION) {
            throw tooManyUnpaid();
        }

        // Where the fee is paid (spec 007 FR-012): refused before a place is taken when the hosting location cannot
        // take
        // payments (#9123).
        PaymentRoute route = paymentAccounts.routeFor(competition.locationId(), competition.entryFeeCents());
        if (!competitionService.takePlace(competition.id())) {
            throw full();
        }
        CompetitionRegistration registration =
                insertHoldingASlot(newRegistration(competition, division, profile, route));

        CheckoutSession session;
        try {
            session =
                    paymentGateway.createCheckout(checkoutRequest(competition, division, profile, registration, route));
        } catch (PaymentGatewayException failed) {
            // Nothing reached Stripe that can be paid: forget the sign-up and give the place back.
            mongoTemplate.remove(
                    Query.query(Criteria.where("_id").is(registration.getId())), CompetitionRegistration.class);
            competitionService.releasePlace(competition.id());
            log.error(
                    "Checkout for registration {} could not be created: {}", registration.getId(), failed.getMessage());
            throw ApiProblems.badGateway(
                    ProblemTypes.PAYMENT_UNAVAILABLE,
                    "Payment is unavailable right now. Nothing was charged; please try again shortly.");
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(registration.getId())),
                new Update().set("payment.checkoutSessionId", session.id()).set("payment.checkoutUrl", session.url()),
                CompetitionRegistration.class);
        support.afterWrite(AuditAction.Create, registration.getId());
        metrics.signUpStarted();
        log.info(
                "Sign-up {} started for competition {} division {}",
                registration.getId(),
                competition.id(),
                division.id());
        return new RegistrationCheckoutDto(registration.getId(), session.url(), registration.getHoldExpiresAt());
    }

    /**
     * Inserts the sign-up in a free unpaid slot, 0 then 1. The two partial unique indexes make both limits hold under
     * concurrency: one active sign-up per division (FR-020) and two unpaid per competition (FR-041). Gives the place
     * back when neither is free.
     */
    private CompetitionRegistration insertHoldingASlot(CompetitionRegistration registration) {
        for (int slot = 0; slot < RegistrationRules.MAX_UNPAID_PER_COMPETITION; slot++) {
            try {
                return mongoTemplate.insert(
                        registration.toBuilder().unpaidSlot(slot).build());
            } catch (DuplicateKeyException taken) {
                if (!String.valueOf(taken.getMessage()).contains(UNPAID_SLOT_INDEX)) {
                    // The same competitor started this division at the same moment.
                    competitionService.releasePlace(registration.getCompetitionId());
                    throw alreadyRegistered();
                }
            }
        }
        competitionService.releasePlace(registration.getCompetitionId());
        throw tooManyUnpaid();
    }

    @Override
    public RegistrationCheckoutDto resumeCheckout(AccountIdentity caller, String registrationId) {
        CompetitionRegistration registration = support.owned(caller, registrationId);
        Instant now = clock.instant();
        boolean awaiting = registration.getStatus() == RegistrationStatus.AWAITING_PAYMENT
                && registration.getPayment() != null
                && registration.getPayment().getCheckoutSessionId() != null;
        // Asked before the hold check: a payment whose webhook is late is still a payment, however long ago.
        if (awaiting && alreadyPaid(registration)) {
            // Sending them back would only show Stripe's "already paid" page.
            throw ApiProblems.conflict(
                    ProblemTypes.PAYMENT_RECEIVED,
                    "Your payment was received. Your sign-up is being confirmed and will show as confirmed shortly.");
        }
        if (!awaiting
                || registration.getHoldExpiresAt() == null
                || !now.isBefore(registration.getHoldExpiresAt())
                || registration.getPayment().getCheckoutUrl() == null) {
            throw ApiProblems.conflict(
                    ProblemTypes.HOLD_EXPIRED,
                    "This sign-up is no longer waiting for payment. Start a new sign-up if you still want to enter.");
        }
        // The open session, not a new one: one sign-up never has two payable checkouts (FR-020, SC-004).
        return new RegistrationCheckoutDto(
                registration.getId(), registration.getPayment().getCheckoutUrl(), registration.getHoldExpiresAt());
    }

    // ---- Reads ----------------------------------------------------------------------------------------------------

    @Override
    public List<RegistrationDto> getOwn(AccountIdentity caller) {
        Optional<SignUpProfile> profile = accountService.findSignUpProfile(caller);
        if (profile.isEmpty()) {
            return List.of();
        }
        Query query = Query.query(Criteria.where("accountId").is(profile.get().accountId()))
                .with(Sort.by(Sort.Order.desc("createdAt")));
        List<CompetitionRegistration> registrations = mongoTemplate.find(query, CompetitionRegistration.class);
        Map<String, Optional<CompetitionDto>> competitions = new HashMap<>();
        List<RegistrationDto> result = new ArrayList<>();
        for (CompetitionRegistration registration : registrations) {
            Optional<CompetitionDto> competition =
                    competitions.computeIfAbsent(registration.getCompetitionId(), competitionService::getForAdmin);
            result.add(support.toDto(registration, competition.orElse(null)));
        }
        return result;
    }

    @Override
    public List<DivisionCompetitorsDto> getListedCompetitors(String competitionId) {
        CompetitionDto competition =
                competitionService.getPublicById(competitionId).orElseThrow(ApiProblems::notFound);
        return listed(competition);
    }

    private List<DivisionCompetitorsDto> listed(CompetitionDto competition) {
        Query query = Query.query(Criteria.where("competitionId")
                .is(competition.id())
                .and("status")
                .is(RegistrationStatus.CONFIRMED));
        Map<String, List<ListedCompetitorDto>> byDivision = new LinkedHashMap<>();
        competition.divisions().forEach(division -> byDivision.put(division.id(), new ArrayList<>()));
        mongoTemplate.find(query, CompetitionRegistration.class).stream()
                .sorted(Comparator.comparing(
                        CompetitionRegistration::getDisplayName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .forEach(registration -> {
                    List<ListedCompetitorDto> list = byDivision.get(registration.getDivisionId());
                    if (list != null) {
                        list.add(new ListedCompetitorDto(
                                registration.getDisplayName(),
                                registration.getAcademy() == null
                                        ? null
                                        : registration.getAcademy().name(),
                                registration.getAffiliation()));
                    }
                });
        return byDivision.entrySet().stream()
                .map(entry -> new DivisionCompetitorsDto(entry.getKey(), List.copyOf(entry.getValue())))
                .toList();
    }

    // ---- Stripe ---------------------------------------------------------------------------------------------------

    @Override
    public void onCheckoutPaid(String registrationId, String checkoutSessionId, String paymentIntentId) {
        CompetitionRegistration registration = findForSession(registrationId, checkoutSessionId);
        if (registration == null) {
            return;
        }
        switch (registration.getStatus()) {
            case CONFIRMED, CANCELLED -> log.info("Payment for registration {} already handled", registrationId);
            case AWAITING_PAYMENT -> {
                CompetitionRegistration confirmed =
                        confirm(registrationId, RegistrationStatus.AWAITING_PAYMENT, paymentIntentId);
                if (confirmed == null) {
                    // The sweep or the expiry event ended the hold a moment ago; treat it as a late payment.
                    onCheckoutPaid(registrationId, checkoutSessionId, paymentIntentId);
                    return;
                }
                afterConfirmed(confirmed);
            }
            case EXPIRED -> lateConfirmOrRefund(registration, paymentIntentId);
            default -> throw new IllegalStateException("Unknown status " + registration.getStatus());
        }
    }

    private void lateConfirmOrRefund(CompetitionRegistration registration, String paymentIntentId) {
        if (registration.getRefund() != null) {
            // A refund was already tried and may have gone through at Stripe even if we saw it fail. Never confirm
            // after that: finish the refund with the same idempotency key (FR-020, SC-004).
            refundLatePayment(registration, paymentIntentId);
            return;
        }
        if (competitionService.takePlace(registration.getCompetitionId())) {
            CompetitionRegistration confirmed;
            try {
                confirmed = confirm(registration.getId(), RegistrationStatus.EXPIRED, paymentIntentId);
            } catch (DuplicateKeyException alreadyEntered) {
                // The competitor started a new sign-up for this division after the hold lapsed.
                confirmed = null;
            }
            if (confirmed != null) {
                log.info("Late payment for registration {} confirmed with a free place", registration.getId());
                afterConfirmed(confirmed);
                return;
            }
            competitionService.releasePlace(registration.getCompetitionId());
            CompetitionRegistration current =
                    mongoTemplate.findById(registration.getId(), CompetitionRegistration.class);
            if (current == null || current.getStatus() != RegistrationStatus.EXPIRED) {
                return;
            }
        }
        refundLatePayment(registration, paymentIntentId);
    }

    private void refundLatePayment(CompetitionRegistration registration, String paymentIntentId) {
        int amount = registration.getPayment().getAmountCents();
        // Throws on failure: the webhook answers 5xx and Stripe retries; the idempotency key prevents a second refund.
        RefundResult refund;
        metrics.refundRequested();
        try {
            refund = paymentGateway.refund(new RefundRequest(
                    registration.getId(),
                    paymentIntentId,
                    amount,
                    "refund-" + registration.getId(),
                    refundRoute(registration)));
        } catch (PaymentGatewayException failed) {
            recordFailedRefund(registration, paymentIntentId, amount, failed);
            throw failed;
        }
        Instant now = clock.instant();
        Update update = support.audited(new Update()
                .set("status", RegistrationStatus.CANCELLED)
                .unset("active")
                .unset("holdExpiresAt")
                .unset("unpaidSlot")
                .set("payment.status", PaymentStatus.PAID)
                .set("payment.paymentIntentId", paymentIntentId)
                .set("payment.paidAt", now)
                .set("cancelledAt", now)
                .set("cancelledBy", CompetitionRegistration.CANCELLED_BY_SYSTEM)
                .set(
                        "refund",
                        Refund.builder()
                                .refundId(refund.refundId())
                                .amountCents(amount)
                                .attempts(1)
                                .status(refund.succeeded() ? RefundStatus.REFUNDED : RefundStatus.PENDING)
                                .requestedAt(now)
                                .completedAt(refund.succeeded() ? now : null)
                                .build()));
        CompetitionRegistration cancelled = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(registration.getId())
                        .and("status")
                        .is(RegistrationStatus.EXPIRED)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                CompetitionRegistration.class);
        if (cancelled == null) {
            return;
        }
        support.afterWrite(AuditAction.Update, cancelled.getId());
        if (refund.succeeded()) {
            metrics.refundSucceeded();
        }
        log.warn(
                "Late payment for registration {} refunded in full: no place left in competition {}",
                cancelled.getId(),
                cancelled.getCompetitionId());
        support.mail(
                cancelled,
                (to, competition, division) -> RegistrationMails.refundedNoPlace(to, competition, division, amount));
    }

    /**
     * Keeps a record that the money was taken and the refund failed, so the organiser sees it (spec edge case: "refund
     * pending", organiser alerted). The webhook then answers 5xx and Stripe's retry tries the same refund again.
     */
    private void recordFailedRefund(
            CompetitionRegistration registration, String paymentIntentId, int amount, RuntimeException failed) {
        Instant now = clock.instant();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id")
                        .is(registration.getId())
                        .and("status")
                        .is(RegistrationStatus.EXPIRED)),
                support.audited(new Update()
                        .set("payment.status", PaymentStatus.PAID)
                        .set("payment.paymentIntentId", paymentIntentId)
                        .set("payment.paidAt", now)
                        .set(
                                "refund",
                                Refund.builder()
                                        .amountCents(amount)
                                        .attempts(1)
                                        .status(RefundStatus.FAILED)
                                        .requestedAt(now)
                                        .failureReason(failed.getMessage())
                                        .build())),
                CompetitionRegistration.class);
        metrics.refundFailed();
        log.error(
                "ALERT refund of registration {} ({} cents) failed and must be resolved by hand if Stripe's retries also"
                        + " fail: {}",
                registration.getId(),
                amount,
                failed.getMessage());
    }

    @Override
    public void onCheckoutExpired(String registrationId, String checkoutSessionId) {
        CompetitionRegistration registration = findForSession(registrationId, checkoutSessionId);
        if (registration != null) {
            expire(Criteria.where("_id").is(registrationId));
        }
    }

    @Override
    public int expireLapsedHolds() {
        // Stripe keeps the session payable for the margin after the hold: wait for it to close first.
        Instant cutoff = clock.instant().minus(RegistrationRules.CHECKOUT_EXPIRY_MARGIN);
        Query lapsed = Query.query(Criteria.where("status")
                        .is(RegistrationStatus.AWAITING_PAYMENT)
                        .and("holdExpiresAt")
                        .lt(cutoff)
                        .and("payment.unconfirmedAlertedAt")
                        .exists(false))
                .limit(SWEEP_BATCH);
        int expired = 0;
        for (CompetitionRegistration registration : mongoTemplate.find(lapsed, CompetitionRegistration.class)) {
            String sessionId = registration.getPayment() == null
                    ? null
                    : registration.getPayment().getCheckoutSessionId();
            CheckoutStatus atStripe;
            try {
                atStripe = sessionId == null
                        ? CheckoutStatus.EXPIRED
                        : paymentGateway.checkoutStatus(sessionId, stripeAccountOf(registration));
            } catch (PaymentGatewayException unknown) {
                if (registration.getHoldExpiresAt().isBefore(clock.instant().minus(UNKNOWN_STATE_ALERT_AFTER))) {
                    // Still unknown a day on: hand it to the organiser and stop asking, so it cannot crowd out the
                    // other lapsed holds in each batch.
                    alertUnconfirmedPayment(registration, "UNKNOWN");
                    continue;
                }
                // Never expire a hold that may have been paid; the next sweep asks again.
                log.warn(
                        "Hold of registration {} kept: Stripe could not be asked ({})",
                        registration.getId(),
                        unknown.getMessage());
                continue;
            }
            if (atStripe == CheckoutStatus.PAID || atStripe == CheckoutStatus.PROCESSING) {
                alertUnconfirmedPayment(registration, atStripe);
            } else if (expire(Criteria.where("_id")
                    .is(registration.getId())
                    .and("holdExpiresAt")
                    .lt(cutoff))) {
                expired++;
            }
        }
        return expired;
    }

    @Override
    public int endHolds(String competitionId) {
        Query holds = Query.query(Criteria.where("competitionId")
                .is(competitionId)
                .and("status")
                .is(RegistrationStatus.AWAITING_PAYMENT));
        int ended = 0;
        for (CompetitionRegistration registration : mongoTemplate.find(holds, CompetitionRegistration.class)) {
            if (expire(Criteria.where("_id").is(registration.getId()))) {
                ended++;
            }
        }
        return ended;
    }

    // ---- Change division ------------------------------------------------------------------------------------------

    @Override
    public RegistrationDto changeOwnDivision(
            AccountIdentity caller, String registrationId, ChangeDivisionCommand command) {
        CompetitionRegistration registration = support.owned(caller, registrationId);
        CompetitionDto competition =
                competitionService.getForAdmin(registration.getCompetitionId()).orElseThrow(ApiProblems::notFound);
        DivisionDto target =
                RegistrationSupport.division(competition, command.divisionId()).orElseThrow(ApiProblems::notFound);
        if (registration.getStatus() != RegistrationStatus.CONFIRMED) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Only a confirmed sign-up can change division.");
        }
        support.refuseIfMedallist(registration);
        RegistrationState state = competition.registrationState();
        if (state != RegistrationState.OPEN && state != RegistrationState.FULL) {
            throw ApiProblems.conflict(
                    ProblemTypes.REGISTRATION_CLOSED,
                    "Registration has closed, so you can no longer change division yourself. Please contact the"
                            + " organiser.");
        }
        if (target.id().equals(registration.getDivisionId())) {
            return support.toDto(registration, competition);
        }
        SignUpProfile profile = accountService
                .findSignUpProfile(caller)
                .filter(SignUpProfile::profileComplete)
                .orElseThrow(Eligibility::profileIncomplete);
        if (!Eligibility.isEligible(
                profile.gender(), profile.belt(), profile.dateOfBirth(), target, competition.date())) {
            throw ApiProblems.conflict(
                    ProblemTypes.NOT_ELIGIBLE,
                    "This division is not open to you: it is for another gender or belt, or an older age category.");
        }
        CompetitionRegistration moved = support.move(registration, target.id(), false);
        log.info("Sign-up {} moved by its competitor to division {}", moved.getId(), target.id());
        return support.toDto(moved, competition);
    }

    /** A paid session with no webhook: keep the place, record it once, and raise it for the organiser. */
    private void alertUnconfirmedPayment(CompetitionRegistration registration, Object atStripe) {
        boolean first = mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(registration.getId())
                                        .and("payment.unconfirmedAlertedAt")
                                        .exists(false)),
                                Update.update("payment.unconfirmedAlertedAt", clock.instant()),
                                CompetitionRegistration.class)
                        .getModifiedCount()
                == 1;
        if (first) {
            metrics.paymentUnconfirmed();
            log.error(
                    "ALERT registration {} is {} at Stripe but no webhook confirmed it: check the webhook endpoint and"
                            + " resend the event, or resolve it by hand (docs/stripe-local.md). Its place stays held.",
                    registration.getId(),
                    atStripe);
        }
    }

    /** Whether Stripe already took the money for this sign-up's session; false when it cannot say. */
    private boolean alreadyPaid(CompetitionRegistration registration) {
        try {
            CheckoutStatus atStripe = paymentGateway.checkoutStatus(
                    registration.getPayment().getCheckoutSessionId(),
                    registration.getPayment().getStripeAccount());
            return atStripe == CheckoutStatus.PAID || atStripe == CheckoutStatus.PROCESSING;
        } catch (PaymentGatewayException unknown) {
            log.warn("Could not ask Stripe about registration {}: {}", registration.getId(), unknown.getMessage());
            return false;
        }
    }

    /** Ends one unpaid hold; the guard on its status makes the place go back exactly once. */
    private boolean expire(Criteria which) {
        Query query = Query.query(which.and("status").is(RegistrationStatus.AWAITING_PAYMENT));
        CompetitionRegistration expired = mongoTemplate.findAndModify(
                query,
                support.audited(new Update()
                        .set("status", RegistrationStatus.EXPIRED)
                        .unset("active")
                        .unset("holdExpiresAt")
                        .unset("unpaidSlot")
                        .set("payment.status", PaymentStatus.FAILED)),
                FindAndModifyOptions.options().returnNew(true),
                CompetitionRegistration.class);
        if (expired == null) {
            return false;
        }
        competitionService.releasePlace(expired.getCompetitionId());
        support.afterWrite(AuditAction.Update, expired.getId());
        metrics.signUpExpired();
        log.info("Sign-up {} expired unpaid; its place is released", expired.getId());
        return true;
    }

    private CompetitionRegistration confirm(String registrationId, RegistrationStatus from, String paymentIntentId) {
        Update update = support.audited(new Update()
                .set("status", RegistrationStatus.CONFIRMED)
                .set("active", Boolean.TRUE)
                .unset("holdExpiresAt")
                .unset("unpaidSlot")
                .set("payment.status", PaymentStatus.PAID)
                .set("payment.paymentIntentId", paymentIntentId)
                .set("payment.paidAt", clock.instant()));
        return mongoTemplate.findAndModify(
                Query.query(
                        Criteria.where("_id").is(registrationId).and("status").is(from)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                CompetitionRegistration.class);
    }

    private void afterConfirmed(CompetitionRegistration confirmed) {
        support.afterWrite(AuditAction.Update, confirmed.getId());
        metrics.signUpConfirmed();
        log.info("Sign-up {} confirmed", confirmed.getId());
        int amount = confirmed.getPayment().getAmountCents();
        support.mail(
                confirmed,
                (to, competition, division) -> RegistrationMails.confirmed(to, competition, division, amount));
    }

    /** The sign-up a Stripe event names, or null when it is unknown or the event is for another session. */
    private CompetitionRegistration findForSession(String registrationId, String checkoutSessionId) {
        CompetitionRegistration registration =
                registrationId == null ? null : mongoTemplate.findById(registrationId, CompetitionRegistration.class);
        if (registration == null) {
            log.warn("Stripe event names registration {}, which does not exist", registrationId);
            return null;
        }
        String stored = registration.getPayment() == null
                ? null
                : registration.getPayment().getCheckoutSessionId();
        if (stored != null && !Objects.equals(stored, checkoutSessionId)) {
            log.warn(
                    "Stripe event for registration {} names session {}, not its own session",
                    registrationId,
                    checkoutSessionId);
            return null;
        }
        return registration;
    }

    // ---- Helpers --------------------------------------------------------------------------------------------------

    /** The account a sign-up's payment was taken on; null for the platform's own. */
    private static String stripeAccountOf(CompetitionRegistration registration) {
        return registration.getPayment() == null
                ? null
                : registration.getPayment().getStripeAccount();
    }

    /** A refund goes back through the account that received the payment (spec 007 FR-014). */
    private PaymentRoute refundRoute(CompetitionRegistration registration) {
        return paymentAccounts.refundRoute(stripeAccountOf(registration), registration.getLocationId());
    }

    private CompetitionRegistration newRegistration(
            CompetitionDto competition, DivisionDto division, SignUpProfile profile, PaymentRoute route) {
        Instant now = clock.instant();
        return CompetitionRegistration.builder()
                .competitionId(competition.id())
                .divisionId(division.id())
                .locationId(competition.locationId())
                .accountId(profile.accountId())
                .status(RegistrationStatus.AWAITING_PAYMENT)
                .active(Boolean.TRUE)
                .holdExpiresAt(RegistrationRules.holdExpiresAt(now, hold))
                .displayName(profile.displayName())
                .academy(profile.academy())
                .affiliation(profile.affiliation())
                .academyKey(TeamKeys.academyKey(profile.academy()))
                .affiliationKey(TeamKeys.affiliationKey(profile.affiliation()))
                .acceptedPublicListingAt(now)
                .acceptedTermsAt(now)
                .payment(Payment.builder()
                        .amountCents(competition.entryFeeCents())
                        .currency(competition.currency())
                        .stripeAccount(route.stripeAccount())
                        .applicationFeeCents(route.applicationFeeCents())
                        .status(PaymentStatus.PENDING)
                        .build())
                .createdOnUtc(auditInfoProvider.currentInstant())
                .createdBy(auditInfoProvider.currentUser())
                .build();
    }

    private CheckoutRequest checkoutRequest(
            CompetitionDto competition,
            DivisionDto division,
            SignUpProfile profile,
            CompetitionRegistration registration,
            PaymentRoute route) {
        String id = registration.getId();
        String signUpPage =
                siteUrl + "/competitions/" + URLEncoder.encode(competition.slug(), StandardCharsets.UTF_8) + "/signup";
        return new CheckoutRequest(
                id,
                competition.id(),
                division.id(),
                competition.name() + " — " + RegistrationMails.label(division),
                registration.getPayment().getAmountCents(),
                registration.getPayment().getCurrency(),
                profile.email(),
                registration.getHoldExpiresAt().plus(RegistrationRules.CHECKOUT_EXPIRY_MARGIN),
                signUpPage + "/complete?registration=" + id,
                signUpPage + "?registration=" + id,
                "checkout-" + id + "-1",
                route);
    }

    private boolean hasActive(String accountId, String competitionId, String divisionId) {
        return mongoTemplate.exists(
                Query.query(Criteria.where("accountId")
                        .is(accountId)
                        .and("competitionId")
                        .is(competitionId)
                        .and("divisionId")
                        .is(divisionId)
                        .and("active")
                        .is(true)),
                CompetitionRegistration.class);
    }

    private long unpaidCount(String accountId, String competitionId) {
        return mongoTemplate.count(
                Query.query(Criteria.where("accountId")
                        .is(accountId)
                        .and("competitionId")
                        .is(competitionId)
                        .and("status")
                        .is(RegistrationStatus.AWAITING_PAYMENT)),
                CompetitionRegistration.class);
    }

    private static ResponseStatusException full() {
        return ApiProblems.conflict(
                ProblemTypes.COMPETITION_FULL, "This competition is full. You have not been charged.");
    }

    private static ResponseStatusException tooManyUnpaid() {
        return ApiProblems.conflict(
                ProblemTypes.TOO_MANY_UNPAID,
                "You already have two unpaid sign-ups in this competition. Pay for or cancel one first.");
    }

    private static ResponseStatusException alreadyRegistered() {
        return ApiProblems.conflict(
                ProblemTypes.ALREADY_REGISTERED,
                "You already have a sign-up in this division. You have not been charged again.");
    }
}
