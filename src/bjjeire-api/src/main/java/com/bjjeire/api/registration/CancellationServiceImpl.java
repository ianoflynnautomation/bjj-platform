package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.competition.CompetitionDto;
import com.bjjeire.api.competition.CompetitionService;
import com.bjjeire.api.organisation.PaymentAccounts;
import com.bjjeire.api.registration.PaymentGateway.PaymentGatewayException;
import com.bjjeire.api.registration.PaymentGateway.RefundRequest;
import com.bjjeire.api.registration.PaymentGateway.RefundResult;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Mongo and Stripe implementation of {@link CancellationService}. A cancellation is saved first, with its refund
 * {@code PENDING}, and only then asked of Stripe with the key {@code refund-<registrationId>}: a crash in between
 * leaves a pending refund that a retry completes, and Stripe's idempotency makes a repeat return the same refund, never
 * a second one (SC-004). A refund Stripe reported failed is retried under a new key,
 * {@code refund-<registrationId>-<attempt>}, because a reused key only replays Stripe's first answer; Stripe refuses to
 * refund more than was paid.
 */
@Slf4j
@Service
public class CancellationServiceImpl implements CancellationService {
    private final MongoTemplate mongoTemplate;
    private final CompetitionService competitionService;
    private final RegistrationService registrationService;
    private final PaymentGateway paymentGateway;
    private final RegistrationSupport support;
    private final Clock clock;
    private final RegistrationMetrics metrics;
    private final PaymentAccounts paymentAccounts;

    public CancellationServiceImpl(
            MongoTemplate mongoTemplate,
            CompetitionService competitionService,
            RegistrationService registrationService,
            PaymentGateway paymentGateway,
            RegistrationSupport support,
            Clock clock,
            RegistrationMetrics metrics,
            PaymentAccounts paymentAccounts) {
        this.mongoTemplate = mongoTemplate;
        this.competitionService = competitionService;
        this.registrationService = registrationService;
        this.paymentGateway = paymentGateway;
        this.support = support;
        this.clock = clock;
        // The same counters the late-payment refund uses: one alert for every refund that needs the organiser.
        this.metrics = metrics;
        this.paymentAccounts = paymentAccounts;
    }

    @Override
    public CancellationDto cancelOwn(AccountIdentity caller, String registrationId) {
        CompetitionRegistration registration = support.owned(caller, registrationId);
        CompetitionDto competition =
                competitionService.getForAdmin(registration.getCompetitionId()).orElseThrow(ApiProblems::notFound);
        // FR-027: refunded in full only before registration closes.
        boolean refund = competition.registrationClosesAt() != null
                && clock.instant().isBefore(competition.registrationClosesAt());
        return cancel(registration, refund, CompetitionRegistration.CANCELLED_BY_COMPETITOR);
    }

    @Override
    public CancellationDto cancelByAdmin(String competitionId, String registrationId, boolean refund) {
        // Refuses a competition at a location the staff member does not work at (spec 007 #9102).
        if (competitionService.getForAdmin(competitionId).isEmpty()) {
            throw ApiProblems.notFound();
        }
        CompetitionRegistration registration = mongoTemplate.findById(registrationId, CompetitionRegistration.class);
        if (registration == null || !competitionId.equals(registration.getCompetitionId())) {
            throw ApiProblems.notFound();
        }
        return cancel(registration, refund, CompetitionRegistration.CANCELLED_BY_ADMIN);
    }

    @Override
    public CompetitionDto cancelCompetition(String competitionId) {
        if (competitionService.cancel(competitionId).isEmpty()) {
            throw ApiProblems.notFound();
        }
        // Holds first: a payment confirmed before this still shows as CONFIRMED below; one after it is a late payment,
        // refunded because a cancelled competition gives no place.
        int holds = registrationService.endHolds(competitionId);

        java.util.Set<String> thisRun = new java.util.HashSet<>();
        for (CompetitionRegistration registration : find(
                Criteria.where("competitionId").is(competitionId).and("status").is(RegistrationStatus.CONFIRMED))) {
            cancel(registration, true, CompetitionRegistration.CANCELLED_BY_COMPETITION);
            thisRun.add(registration.getId());
        }

        // Resume an earlier run that stopped part way: refunds that failed, or were saved but never reached Stripe.
        // A refund that failed just now is left for the organiser's next attempt rather than hammered at once.
        int retried = 0;
        // Every refund of the competition that failed, whoever cancelled, so the organiser has one place to retry.
        for (CompetitionRegistration registration : find(Criteria.where("competitionId")
                .is(competitionId)
                .orOperator(
                        Criteria.where("refund.status").is(RefundStatus.FAILED),
                        Criteria.where("refund.status")
                                .is(RefundStatus.PENDING)
                                .and("refund.refundId")
                                .exists(false)
                                .and("cancelledBy")
                                .is(CompetitionRegistration.CANCELLED_BY_COMPETITION)))) {
            if (thisRun.contains(registration.getId())) {
                continue;
            }
            issueRefund(registration);
            retried++;
        }
        log.info(
                "Competition {} cancelled: {} sign-up(s) cancelled and refunded, {} refund(s) retried, {} hold(s) ended",
                competitionId,
                thisRun.size(),
                retried,
                holds);
        return competitionService.getForAdmin(competitionId).orElseThrow(ApiProblems::notFound);
    }

    @Override
    public void onRefundUpdated(String registrationId, String refundId, String status, String failureReason) {
        CompetitionRegistration registration =
                registrationId == null ? null : mongoTemplate.findById(registrationId, CompetitionRegistration.class);
        if (registration == null || registration.getRefund() == null) {
            log.warn("Stripe refund {} names registration {}, which has no refund", refundId, registrationId);
            return;
        }
        String stored = registration.getRefund().getRefundId();
        if (stored != null && !Objects.equals(stored, refundId)) {
            log.warn("Stripe refund {} is not the refund {} of registration {}", refundId, stored, registrationId);
            return;
        }
        Criteria unsettled = Criteria.where("_id")
                .is(registrationId)
                .and("refund.status")
                .in(RefundStatus.PENDING, RefundStatus.FAILED);
        switch (status == null ? "" : status) {
            case "succeeded" -> {
                CompetitionRegistration refunded = mongoTemplate.findAndModify(
                        Query.query(unsettled),
                        support.audited(new Update()
                                .set("refund.refundId", refundId)
                                .set("refund.status", RefundStatus.REFUNDED)
                                .set("refund.completedAt", clock.instant())
                                .unset("refund.failureReason")),
                        FindAndModifyOptions.options().returnNew(true),
                        CompetitionRegistration.class);
                if (refunded == null) {
                    log.info("Refund of registration {} already recorded as completed", registrationId);
                    return;
                }
                support.afterWrite(AuditAction.Update, registrationId);
                metrics.refundSucceeded();
                int amount = refunded.getRefund().getAmountCents();
                support.mail(
                        refunded,
                        (to, competition, division) ->
                                RegistrationMails.refundCompleted(to, competition, division, amount));
            }
            case "failed", "canceled" -> {
                boolean changed = mongoTemplate
                                .updateFirst(
                                        Query.query(Criteria.where("_id")
                                                .is(registrationId)
                                                .and("refund.status")
                                                .is(RefundStatus.PENDING)),
                                        support.audited(new Update()
                                                .set("refund.refundId", refundId)
                                                .set("refund.status", RefundStatus.FAILED)
                                                .set("refund.failureReason", failureReason)),
                                        CompetitionRegistration.class)
                                .getModifiedCount()
                        == 1;
                if (changed) {
                    support.afterWrite(AuditAction.Update, registrationId);
                    alertRefundFailure(registrationId, registration.getRefund().getAmountCents(), failureReason);
                }
            }
            default -> log.debug("Refund {} of registration {} is {}", refundId, registrationId, status);
        }
    }

    // ---- Helpers --------------------------------------------------------------------------------------------------

    private CancellationDto cancel(CompetitionRegistration registration, boolean refundWanted, String cancelledBy) {
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            return CancellationDto.of(registration);
        }
        if (registration.getStatus() != RegistrationStatus.CONFIRMED) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT,
                    "Only a confirmed sign-up can be cancelled. An unpaid sign-up ends by itself when its hold runs"
                            + " out.");
        }
        // FR-026: refused while a medal names this sign-up. Cancelling the whole competition refunds everyone,
        // medallists included.
        if (!CompetitionRegistration.CANCELLED_BY_COMPETITION.equals(cancelledBy)) {
            support.refuseIfMedallist(registration);
        }
        Payment payment = registration.getPayment();
        boolean refund = refundWanted && isRefundable(payment);
        Instant now = clock.instant();
        Update update = support.audited(new Update()
                .set("status", RegistrationStatus.CANCELLED)
                .unset("active")
                .set("cancelledAt", now)
                .set("cancelledBy", cancelledBy));
        if (refund) {
            update.set(
                    "refund",
                    Refund.builder()
                            .amountCents(payment.getAmountCents())
                            .status(RefundStatus.PENDING)
                            .requestedAt(now)
                            .build());
        }
        CompetitionRegistration cancelled = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(registration.getId())
                        .and("status")
                        .is(RegistrationStatus.CONFIRMED)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                CompetitionRegistration.class);
        if (cancelled == null) {
            return cancelledMeanwhile(registration.getId());
        }
        if (!CompetitionRegistration.CANCELLED_BY_COMPETITION.equals(cancelledBy)) {
            support.undoCancellationIfMedallist(cancelled);
        }
        competitionService.releasePlace(cancelled.getCompetitionId());
        support.afterWrite(AuditAction.Update, cancelled.getId());
        log.info(
                "Sign-up {} cancelled by {}, {}",
                cancelled.getId(),
                cancelledBy,
                refund ? "refund requested" : "no refund");
        if (refund) {
            cancelled = issueRefund(cancelled);
        }

        mailCancellation(cancelled, cancelledBy);
        return CancellationDto.of(cancelled);
    }

    /** Money was taken that is due back. Without a recorded Stripe payment the refund is recorded as failed. */
    private static boolean isRefundable(Payment payment) {
        return payment != null && payment.getAmountCents() > 0;
    }

    /** Another request cancelled it a moment ago: report what that one did. */
    private CancellationDto cancelledMeanwhile(String registrationId) {
        CompetitionRegistration current = mongoTemplate.findById(registrationId, CompetitionRegistration.class);
        if (current != null && current.getStatus() == RegistrationStatus.CANCELLED) {
            return CancellationDto.of(current);
        }
        throw ApiProblems.conflict(
                ProblemTypes.CONFLICT, "The sign-up was changed meanwhile. Reload it and try again.");
    }

    private void mailCancellation(CompetitionRegistration done, String cancelledBy) {
        if (CompetitionRegistration.CANCELLED_BY_COMPETITION.equals(cancelledBy)) {
            int amount = done.getRefund() == null ? 0 : done.getRefund().getAmountCents();
            support.mail(
                    done,
                    (to, competition, division) ->
                            RegistrationMails.competitionCancelled(to, competition, division, amount));
        } else {
            support.mail(
                    done,
                    (to, competition, division) ->
                            RegistrationMails.cancelled(to, competition, division, done.getRefund()));
        }
    }

    /** Asks Stripe for the saved refund and records the answer. Never throws for a Stripe failure. */
    private CompetitionRegistration issueRefund(CompetitionRegistration registration) {
        Refund refund = registration.getRefund();
        String id = registration.getId();
        Criteria unsettled =
                Criteria.where("_id").is(id).and("refund.status").in(RefundStatus.PENDING, RefundStatus.FAILED);
        // A refund Stripe failed is asked for again under a new key; one that never reached Stripe reuses its key.
        // A failed refund reached Stripe at least once (a late-payment refund, or one whose save was lost, may still
        // read 0), so its retry always takes a key Stripe has not seen.
        int asked = Math.max(1, refund.getAttempts());
        int attempt = refund.getStatus() == RefundStatus.FAILED ? asked + 1 : asked;
        String key = attempt == 1 ? "refund-" + id : "refund-" + id + "-" + attempt;
        String paymentIntentId = registration.getPayment().getPaymentIntentId();
        if (paymentIntentId == null) {
            recordRefundFailure(
                    id, attempt, refund.getAmountCents(), "No Stripe payment is recorded for this sign-up.");
            return mongoTemplate.findById(id, CompetitionRegistration.class);
        }
        metrics.refundRequested();
        try {
            RefundResult result = paymentGateway.refund(new RefundRequest(
                    id,
                    paymentIntentId,
                    refund.getAmountCents(),
                    key,
                    // The account that received the payment, whatever the payment mode is now (FR-014, FR-017).
                    paymentAccounts.refundRoute(
                            registration.getPayment().getStripeAccount(), registration.getLocationId())));
            Update update = support.audited(new Update()
                    .set("refund.attempts", attempt)
                    .set("refund.refundId", result.refundId())
                    .set("refund.status", result.succeeded() ? RefundStatus.REFUNDED : RefundStatus.PENDING)
                    .unset("refund.failureReason"));
            if (result.succeeded()) {
                update.set("refund.completedAt", clock.instant());
            }
            // Guarded: a refund webhook that already completed it is not set back to pending.
            boolean recorded = mongoTemplate
                            .updateFirst(Query.query(unsettled), update, CompetitionRegistration.class)
                            .getModifiedCount()
                    == 1;
            if (recorded && result.succeeded()) {
                metrics.refundSucceeded();
            }
        } catch (PaymentGatewayException failed) {
            recordRefundFailure(id, attempt, refund.getAmountCents(), failed.getMessage());
            return mongoTemplate.findById(id, CompetitionRegistration.class);
        }
        support.afterWrite(AuditAction.Update, id);
        return mongoTemplate.findById(id, CompetitionRegistration.class);
    }

    private void recordRefundFailure(String id, int attempt, int amountCents, String reason) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id")
                        .is(id)
                        .and("refund.status")
                        .in(RefundStatus.PENDING, RefundStatus.FAILED)),
                support.audited(new Update()
                        .set("refund.attempts", attempt)
                        .set("refund.status", RefundStatus.FAILED)
                        .set("refund.failureReason", reason)),
                CompetitionRegistration.class);
        support.afterWrite(AuditAction.Update, id);
        alertRefundFailure(id, amountCents, reason);
    }

    private void alertRefundFailure(String registrationId, int amountCents, String reason) {
        metrics.refundFailed();
        log.error(
                "ALERT refund of registration {} ({} cents) failed and must be resolved by hand: {}",
                registrationId,
                amountCents,
                reason);
    }

    private List<CompetitionRegistration> find(Criteria criteria) {
        return mongoTemplate.find(Query.query(criteria), CompetitionRegistration.class);
    }
}
