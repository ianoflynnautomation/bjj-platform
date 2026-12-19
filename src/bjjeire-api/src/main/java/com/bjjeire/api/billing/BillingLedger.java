package com.bjjeire.api.billing;

import com.bjjeire.api.billing.PaymentProcessor.ChargeRequest;
import com.bjjeire.api.billing.PaymentProcessor.ChargeResult;
import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipChanged;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.membership.PlanPrice;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.PaymentAccounts;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.staff.StaffLoginState;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

/**
 * The gym's money ledger (ADR-0033): raises invoices from memberships, charges saved methods through the
 * {@link PaymentProcessor} port, retries on the owner's days, and applies the processor's events. Every step can run
 * twice, or in two copies of the API at once, without raising, charging or confirming twice:
 *
 * <ul>
 *   <li>an invoice's {@code runKey} is unique, and a membership's next billing date moves only from the date it was
 *       raised for;
 *   <li>a charge is claimed by clearing {@code nextAttemptOn} only where it still holds the day being run;
 *   <li>a payment moves from {@code pending} once, so a redelivered event changes nothing.
 * </ul>
 */
@Slf4j
@Component
public class BillingLedger {
    static final String PROCESSOR_UNAVAILABLE = "processor_unavailable";
    static final String BILLING_PATH = "/m/billing";

    private final MongoTemplate mongoTemplate;
    private final PaymentProcessor processor;
    private final PaymentAccounts paymentAccounts;
    private final LocationGuard locationGuard;
    private final BillingMailSender mail;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final BjjEireProperties properties;

    /** Wires the collaborators. */
    public BillingLedger(
            MongoTemplate mongoTemplate,
            PaymentProcessor processor,
            PaymentAccounts paymentAccounts,
            LocationGuard locationGuard,
            BillingMailSender mail,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            BjjEireProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.processor = processor;
        this.paymentAccounts = paymentAccounts;
        this.locationGuard = locationGuard;
        this.mail = mail;
        this.events = events;
        this.transactions = transactions;
        this.properties = properties;
    }

    /** @return the location's rules, or the defaults before the owner saves any */
    BillingSettings settings(String locationId) {
        BillingSettings stored = mongoTemplate.findById(locationId, BillingSettings.class);
        return stored == null ? BillingSettings.defaults(locationId) : stored;
    }

    /**
     * Where a gym charge at {@code locationId} is made. Gym money always goes to a connected account (FR-017): a charge
     * on the platform's own account would be held by the platform.
     *
     * @throws ResponseStatusException 409 {@code payment-account-missing} when there is none
     */
    PaymentRoute requireRoute(String locationId, int amount) {
        PaymentRoute route = paymentAccounts.routeFor(locationId, amount);
        if (route.stripeAccount() == null) {
            throw ApiProblems.conflict(
                    ProblemTypes.PAYMENT_ACCOUNT_MISSING, "Connect a payment account before taking gym payments.");
        }
        return route;
    }

    /** The key a payer's processor customer is stored under: one customer per processor and connected account. */
    String customerKey(PaymentRoute route) {
        return processor.name() + ":" + route.stripeAccount();
    }

    /** @return the payer's customer on this route, made at the processor when they have none yet */
    String customerFor(Payer payer, PaymentRoute route) {
        String key = customerKey(route);
        String existing = payer.getProcessorCustomerRefs() == null
                ? null
                : payer.getProcessorCustomerRefs().get(key);
        if (existing != null) {
            return existing;
        }
        String created = processor.createCustomer(
                new PaymentProcessor.CustomerRequest(payer.getId(), payer.getName(), payer.getEmail(), route));
        if (payer.getProcessorCustomerRefs() == null) {
            payer.setProcessorCustomerRefs(new LinkedHashMap<>());
        }
        payer.getProcessorCustomerRefs().put(key, created);
        if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(payer.getId())), Payer.class)) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(payer.getId())),
                    new Update().set("processorCustomerRefs." + key, created),
                    Payer.class);
        }
        return created;
    }

    /**
     * Raises one invoice for the first period of memberships opened together (a family joins once). Memberships in a
     * trial, or on a plan with nothing to pay, are left to the billing run.
     *
     * @return the invoice, or empty when nothing is due now
     */
    Optional<Invoice> raiseFirst(List<Membership> memberships, Instant now) {
        List<Membership> due = memberships.stream()
                .filter(membership -> !Membership.TRIAL.equals(membership.getState()))
                .toList();
        if (due.isEmpty()) {
            return Optional.empty();
        }
        return raise(due, due.getFirst().getStartsOn(), true, now);
    }

    /**
     * Raises one invoice for a charge outside the membership schedule: a private lesson or a late fee (spec 010 slice
     * S7). It goes to the member's payer and is charged by the next run. The same kind and reference raise it once.
     *
     * @return the invoice id, or empty when the member has no payer
     */
    Optional<String> raiseOneOff(BillingService.OneOffCharge charge, LocalDate today, Instant now) {
        Member member = mongoTemplate.findById(charge.memberId(), Member.class);
        if (member == null || member.getPayerId() == null || Member.DELETED.equals(member.getState())) {
            return Optional.empty();
        }
        String runKey = charge.kind() + "|" + charge.refId();
        InvoiceMaths.Priced priced = InvoiceMaths.price(
                List.of(new InvoiceMaths.Charge(
                        charge.kind(),
                        charge.refId(),
                        member.getId(),
                        charge.description(),
                        charge.amount(),
                        List.of())),
                settings(charge.locationId()).taxPolicy());
        Invoice invoice = Invoice.builder()
                .id(new ObjectId().toHexString())
                .runKey(runKey)
                .payerId(member.getPayerId())
                .locationId(charge.locationId())
                .lines(priced.lines())
                .discounts(priced.discounts())
                .taxTotal(priced.taxTotal())
                .total(priced.total())
                .refunded(0)
                .currency(charge.currency())
                .periodStart(today)
                .issuedAt(now)
                .dueOn(today)
                .status(priced.total() == 0 ? Invoice.PAID : Invoice.OPEN)
                .nextAttemptOn(priced.total() == 0 ? null : today)
                .version(0L)
                .build();
        try {
            mongoTemplate.insert(invoice);
        } catch (DuplicateKeyException raisedBefore) {
            Invoice existing =
                    mongoTemplate.findOne(Query.query(Criteria.where("runKey").is(runKey)), Invoice.class);
            return Optional.ofNullable(existing).map(Invoice::getId);
        }
        String invoiceId = invoice.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new InvoiceRaised(invoiceId)));
        return Optional.of(invoiceId);
    }

    /**
     * Raises a front-desk sale's invoice as a draft (slice S9): priced with the location's tax rules, to the member's
     * payer when there is one, and never charged by the billing run. The same sale raises one invoice.
     *
     * @return the invoice
     */
    Invoice raiseDesk(BillingService.DeskCharge charge, LocalDate today, Instant now) {
        String runKey = Invoice.DESK_SALE + charge.saleId();
        Invoice existing =
                mongoTemplate.findOne(Query.query(Criteria.where("runKey").is(runKey)), Invoice.class);
        if (existing != null) {
            return existing;
        }
        String payerId = null;
        if (charge.memberId() != null) {
            Member member = mongoTemplate.findById(charge.memberId(), Member.class);
            payerId = member == null ? null : member.getPayerId();
        }
        InvoiceMaths.TaxPolicy tax = settings(charge.locationId()).taxPolicy();
        List<InvoiceMaths.Charge> charges = new ArrayList<>();
        for (BillingService.DeskLine line : charge.lines()) {
            Integer rate = line.taxRate() != null ? line.taxRate() : tax.rateFor(line.taxKind());
            charges.add(new InvoiceMaths.Charge(
                    InvoiceLine.SALE,
                    charge.saleId(),
                    charge.memberId(),
                    line.description(),
                    line.amount(),
                    List.of(),
                    rate));
        }
        InvoiceMaths.Priced priced = InvoiceMaths.price(charges, tax);
        Invoice invoice = Invoice.builder()
                .id(new ObjectId().toHexString())
                .runKey(runKey)
                .payerId(payerId)
                .locationId(charge.locationId())
                .lines(priced.lines())
                .discounts(priced.discounts())
                .taxTotal(priced.taxTotal())
                .total(priced.total())
                .refunded(0)
                .currency(charge.currency())
                .periodStart(today)
                .issuedAt(now)
                .dueOn(today)
                .status(Invoice.DRAFT)
                .version(0L)
                .build();
        try {
            mongoTemplate.insert(invoice);
        } catch (DuplicateKeyException raisedBefore) {
            return mongoTemplate.findOne(Query.query(Criteria.where("runKey").is(runKey)), Invoice.class);
        }
        return invoice;
    }

    /** @return true when the draft desk invoice is now void, or already was */
    boolean voidDesk(String invoiceId) {
        Invoice invoice = mongoTemplate.findById(invoiceId, Invoice.class);
        if (invoice == null || Invoice.VOID.equals(invoice.getStatus())) {
            return true;
        }
        return mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(invoiceId)
                                        .and("status")
                                        .is(Invoice.DRAFT)),
                                new Update().set("status", Invoice.VOID).inc("version", 1),
                                Invoice.class)
                        .getModifiedCount()
                > 0;
    }

    /**
     * Records cash taken at the desk for a draft desk invoice, and marks it paid. Cash needs no processor event: the
     * desk holds the money.
     *
     * @return false when the invoice is no longer a draft
     */
    boolean payDeskCash(Invoice invoice, String paymentId, String recordedBy, Instant now) {
        // The invoice, the payment and its event are one transaction: none of them is left without the others.
        Boolean paid = transactions.execute(status -> claimDeskCash(invoice, paymentId, recordedBy, now));
        return Boolean.TRUE.equals(paid);
    }

    private boolean claimDeskCash(Invoice invoice, String paymentId, String recordedBy, Instant now) {
        boolean claimed = mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(invoice.getId())
                                        .and("status")
                                        .is(Invoice.DRAFT)),
                                new Update().set("status", Invoice.PAID).inc("version", 1),
                                Invoice.class)
                        .getModifiedCount()
                > 0;
        if (!claimed) {
            return false;
        }
        mongoTemplate.insert(Payment.builder()
                .id(paymentId)
                .invoiceId(invoice.getId())
                .payerId(invoice.getPayerId())
                .memberId(deskMember(invoice))
                .locationId(invoice.getLocationId())
                .processor(Payment.PROCESSOR_NONE)
                .method(Payment.CASH)
                .amount(invoice.getTotal())
                .currency(invoice.getCurrency())
                .status(Payment.SUCCEEDED)
                .at(now)
                .recordedBy(recordedBy)
                .version(0L)
                .build());
        events.publishEvent(new PaymentSucceeded(paymentId));
        return true;
    }

    /**
     * Sends a draft desk invoice to a reader. The payment stays {@code pending} until the processor's event, read back
     * by id, says how it ended.
     *
     * @throws ResponseStatusException 409 when the invoice is not a draft or a payment is already on its way, 503 when
     *     the processor cannot be reached
     */
    void startDeskCard(Invoice invoice, String paymentId, String readerRef, Instant now) {
        if (!Invoice.DRAFT.equals(invoice.getStatus()) || pendingPayment(invoice.getId())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "A payment for this sale is already under way or done.");
        }
        PaymentRoute route = requireRoute(invoice.getLocationId(), invoice.getTotal());
        Payment payment = Payment.builder()
                .id(paymentId)
                .invoiceId(invoice.getId())
                .payerId(invoice.getPayerId())
                .memberId(deskMember(invoice))
                .locationId(invoice.getLocationId())
                .processor(processor.name())
                .processorAccount(route.stripeAccount())
                .method(Payment.TERMINAL)
                .amount(invoice.getTotal())
                .currency(invoice.getCurrency())
                .applicationFee(route.applicationFeeCents())
                .status(Payment.PENDING)
                .at(now)
                .version(0L)
                .build();
        mongoTemplate.insert(payment);
        try {
            String ref = processor.startInPersonPayment(new PaymentProcessor.InPersonRequest(
                    paymentId,
                    invoice.getId(),
                    invoice.getTotal(),
                    invoice.getCurrency(),
                    readerRef,
                    route,
                    "Front desk sale"));
            mongoTemplate.updateFirst(byId(paymentId), Update.update("processorRef", ref), Payment.class);
        } catch (PaymentProcessor.ProcessorException unreachable) {
            mongoTemplate.updateFirst(
                    Query.query(
                            Criteria.where("_id").is(paymentId).and("status").is(Payment.PENDING)),
                    Update.update("status", Payment.FAILED).set("failureCode", PROCESSOR_UNAVAILABLE),
                    Payment.class);
            throw ApiProblems.serviceUnavailable("The card reader could not be reached. Try again or take cash.");
        }
    }

    /**
     * Stops a reader payment that has not gone through. The payment fails here only once the processor has cancelled
     * it, so a card taken at the same moment is never lost.
     *
     * @return true when it is cancelled; false when it already went through
     */
    boolean cancelDeskCard(String paymentId, String readerRef) {
        Payment payment = mongoTemplate.findById(paymentId, Payment.class);
        if (payment == null || !Payment.PENDING.equals(payment.getStatus())) {
            return payment != null && Payment.FAILED.equals(payment.getStatus());
        }
        if (payment.getProcessorRef() == null) {
            // The request to the reader has not come back: cancelling now could miss a card tapped a moment later.
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "The reader is still being contacted. Wait a moment, then cancel.");
        }
        PaymentRoute route = paymentAccounts.refundRoute(payment.getProcessorAccount(), payment.getLocationId());
        boolean cancelled;
        try {
            cancelled = processor.cancelInPersonPayment(readerRef, payment.getProcessorRef(), route);
        } catch (PaymentProcessor.ProcessorException unreachable) {
            throw ApiProblems.serviceUnavailable("The card reader could not be reached. Try again.");
        }
        if (!cancelled) {
            return false;
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(paymentId).and("status").is(Payment.PENDING)),
                Update.update("status", Payment.FAILED)
                        .set("failureCode", "cancelled")
                        .inc("version", 1),
                Payment.class);
        return true;
    }

    /** @return what the desk invoices took and gave back: card and cash that went through, refunds not failed */
    BillingService.DeskFigures deskFigures(List<String> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return new BillingService.DeskFigures(0, 0, 0, 0);
        }
        List<Payment> payments = mongoTemplate.find(
                Query.query(
                        Criteria.where("invoiceId").in(invoiceIds).and("status").is(Payment.SUCCEEDED)),
                Payment.class);
        int card = 0;
        int cash = 0;
        Map<String, Boolean> byCash = new LinkedHashMap<>();
        for (Payment payment : payments) {
            boolean isCash = Payment.PROCESSOR_NONE.equals(payment.getProcessor());
            byCash.put(payment.getId(), isCash);
            if (isCash) {
                cash += payment.getAmount();
            } else {
                card += payment.getAmount();
            }
        }
        int refunds = 0;
        int cashRefunds = 0;
        if (!byCash.isEmpty()) {
            for (Refund refund : mongoTemplate.find(
                    Query.query(Criteria.where("paymentId")
                            .in(byCash.keySet())
                            .and("status")
                            .in(Refund.PENDING, Refund.SUCCEEDED)),
                    Refund.class)) {
                refunds += refund.getAmount();
                if (Boolean.TRUE.equals(byCash.get(refund.getPaymentId()))) {
                    cashRefunds += refund.getAmount();
                }
            }
        }
        return new BillingService.DeskFigures(card, cash, refunds, cashRefunds);
    }

    private static String deskMember(Invoice invoice) {
        return invoice.getLines().isEmpty()
                ? null
                : invoice.getLines().getFirst().memberId();
    }

    /**
     * Voids a one-off charge that was never collected: open or past due, with no payment on its way.
     *
     * @return true when the charge is void or was never raised; false when it was paid or a payment is pending
     */
    boolean voidOneOff(String kind, String refId) {
        Invoice invoice =
                mongoTemplate.findOne(Query.query(Criteria.where("runKey").is(kind + "|" + refId)), Invoice.class);
        if (invoice == null || Invoice.VOID.equals(invoice.getStatus())) {
            return true;
        }
        if (pendingPayment(invoice.getId())) {
            return false;
        }
        return mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(invoice.getId())
                                        .and("version")
                                        .is(invoice.getVersion())
                                        .and("status")
                                        .in(Invoice.OPEN, Invoice.PAST_DUE)),
                                new Update()
                                        .set("status", Invoice.VOID)
                                        .unset("nextAttemptOn")
                                        .inc("version", 1),
                                Invoice.class)
                        .getModifiedCount()
                > 0;
    }

    /**
     * Raises every period that has come due at one location: one invoice per payer, with a line per member.
     *
     * @return how many invoices were raised
     */
    int raiseDue(String locationId, LocalDate today, Instant now) {
        Query query = Query.query(Criteria.where("soldAtLocationId")
                .is(locationId)
                .and("billingMode")
                .is(Membership.PROCESSOR)
                .and("state")
                .in(Membership.ACTIVE, Membership.CANCELLING, Membership.PAST_DUE, Membership.TRIAL)
                .and("nextBillingOn")
                .lte(today));
        Map<String, List<Membership>> groups = new LinkedHashMap<>();
        for (Membership membership : mongoTemplate.find(query, Membership.class)) {
            String payerId = notDue(membership, today) ? null : payerOf(membership);
            if (payerId != null) {
                groups.computeIfAbsent(payerId + "|" + membership.getNextBillingOn(), key -> new ArrayList<>())
                        .add(membership);
            }
        }
        int raised = 0;
        for (List<Membership> group : groups.values()) {
            if (raise(group, group.getFirst().getNextBillingOn(), false, now).isPresent()) {
                raised++;
            }
        }
        return raised;
    }

    /** A trial still running, or a cancelling membership whose next period starts on or after its end. */
    private static boolean notDue(Membership membership, LocalDate today) {
        if (Membership.TRIAL.equals(membership.getState())) {
            return membership.getEndsOn() != null && today.isBefore(membership.getEndsOn());
        }
        return membership.getEndsOn() != null && !membership.getNextBillingOn().isBefore(membership.getEndsOn());
    }

    /** @return who pays for the membership's member, or null (logged) when no one does */
    private String payerOf(Membership membership) {
        Member member = mongoTemplate.findById(membership.getMemberId(), Member.class);
        if (member == null || member.getPayerId() == null || Member.DELETED.equals(member.getState())) {
            log.warn("Membership {} is due but its member has no payer; not billed", membership.getId());
            return null;
        }
        return member.getPayerId();
    }

    /**
     * Charges every open invoice at one location whose next attempt has come. Each is claimed first, so a second copy
     * of the run skips it.
     */
    void chargeDue(String locationId, LocalDate today, Instant now) {
        Query due = Query.query(Criteria.where("locationId")
                .is(locationId)
                .and("status")
                .is(Invoice.OPEN)
                .and("nextAttemptOn")
                .lte(today));
        for (Invoice candidate : mongoTemplate.find(due, Invoice.class)) {
            if (pendingPayment(candidate.getId())) {
                // The payer is paying it on the hosted page, or a debit is on its way: never charge it twice.
                continue;
            }
            Invoice claimed = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id")
                            .is(candidate.getId())
                            .and("status")
                            .is(Invoice.OPEN)
                            .and("nextAttemptOn")
                            .is(candidate.getNextAttemptOn())),
                    // The version moves too, so pay-now or a newly saved method cannot claim it alongside the run.
                    new Update().unset("nextAttemptOn").inc("version", 1),
                    FindAndModifyOptions.options().returnNew(true),
                    Invoice.class);
            if (claimed != null) {
                charge(claimed, now);
            }
        }
    }

    /** Charges the payer's open invoices now that a method is saved: the first period of a join, or a retry. */
    void chargeOpenFor(String payerId, Instant now) {
        Query open =
                Query.query(Criteria.where("payerId").is(payerId).and("status").in(Invoice.OPEN, Invoice.PAST_DUE));
        for (Invoice candidate : mongoTemplate.find(open, Invoice.class)) {
            if (pendingPayment(candidate.getId())) {
                continue;
            }
            Invoice claimed = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id")
                            .is(candidate.getId())
                            .and("version")
                            .is(candidate.getVersion())),
                    new Update().unset("nextAttemptOn").inc("version", 1),
                    FindAndModifyOptions.options().returnNew(true),
                    Invoice.class);
            if (claimed != null) {
                charge(claimed, now);
            }
        }
    }

    /** Applies an event the processor served when asked by id. Running it twice changes nothing. */
    void apply(LedgerEvent event, Instant now) {
        switch (event.kind()) {
            case METHOD_SAVED -> methodSaved(event, now);
            case PAYMENT_SUCCEEDED -> paymentSucceeded(event, now);
            case PAYMENT_FAILED -> paymentFailed(event, now);
            case PAYMENT_ABANDONED -> paymentAbandoned(event);
            case REFUND_SUCCEEDED -> refundSettled(event.refundId(), Refund.SUCCEEDED, event.processorRef());
            case REFUND_FAILED -> refundSettled(event.refundId(), Refund.FAILED, event.processorRef());
            default -> log.debug("Ledger event {} needs nothing", event.kind());
        }
    }

    /**
     * Moves a refund out of {@code pending} once, and counts a success against its invoice.
     *
     * @return whether this call moved it
     */
    /**
     * Reserves {@code amount} of a succeeded payment for a refund, in one conditional write, so refunds at the same
     * moment can never give back more than was paid.
     *
     * @return false when less than {@code amount} is left
     */
    boolean reserveRefund(Payment payment, int amount) {
        int mostAlreadyGiven = payment.getAmount() - amount;
        if (mostAlreadyGiven < 0) {
            return false;
        }
        return mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(payment.getId())
                                        .and("status")
                                        .is(Payment.SUCCEEDED)
                                        .orOperator(
                                                Criteria.where("refunded").lte(mostAlreadyGiven),
                                                Criteria.where("refunded").exists(false))),
                                new Update().inc("refunded", amount),
                                Payment.class)
                        .getModifiedCount()
                > 0;
    }

    boolean refundSettled(String refundId, String status, String processorRef) {
        if (refundId == null) {
            return false;
        }
        Update update = new Update().set("status", status).inc("version", 1);
        if (processorRef != null) {
            update.set("processorRef", processorRef);
        }
        Refund refund = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(refundId).and("status").is(Refund.PENDING)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                Refund.class);
        if (refund == null) {
            return false;
        }
        if (Refund.FAILED.equals(status)) {
            mongoTemplate.updateFirst(
                    byId(refund.getPaymentId()), new Update().inc("refunded", -refund.getAmount()), Payment.class);
        }
        if (Refund.SUCCEEDED.equals(status) && refund.getInvoiceId() != null) {
            Invoice invoice = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id").is(refund.getInvoiceId())),
                    new Update().inc("refunded", refund.getAmount()).inc("version", 1),
                    FindAndModifyOptions.options().returnNew(true),
                    Invoice.class);
            if (invoice != null) {
                String next =
                        invoice.getRefunded() >= invoice.getTotal() ? Invoice.REFUNDED : Invoice.PARTIALLY_REFUNDED;
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(invoice.getId())),
                        Update.update("status", next),
                        Invoice.class);
            }
        }
        return true;
    }

    private Optional<Invoice> raise(List<Membership> memberships, LocalDate periodStart, boolean first, Instant now) {
        Membership lead = memberships.getFirst();
        String locationId = lead.getSoldAtLocationId();
        Member leadMember = mongoTemplate.findById(lead.getMemberId(), Member.class);
        if (leadMember == null || leadMember.getPayerId() == null) {
            return Optional.empty();
        }
        Charges charges = chargesFor(memberships, locationId, first);
        if (charges.items().isEmpty()) {
            return Optional.empty();
        }
        InvoiceMaths.Priced priced =
                InvoiceMaths.price(charges.items(), settings(locationId).taxPolicy());
        List<String> membershipIds =
                memberships.stream().map(Membership::getId).sorted().toList();
        Invoice invoice = Invoice.builder()
                .id(new ObjectId().toHexString())
                .runKey(leadMember.getPayerId() + "|" + locationId + "|" + periodStart + "|"
                        + String.join(",", membershipIds))
                .payerId(leadMember.getPayerId())
                .locationId(locationId)
                .membershipIds(membershipIds)
                .lines(priced.lines())
                .discounts(priced.discounts())
                .taxTotal(priced.taxTotal())
                .total(priced.total())
                .refunded(0)
                .currency(charges.currency())
                .periodStart(periodStart)
                .issuedAt(now)
                .dueOn(periodStart)
                .status(priced.total() == 0 ? Invoice.PAID : Invoice.OPEN)
                .nextAttemptOn(priced.total() == 0 || first ? null : periodStart)
                .version(0L)
                .build();
        boolean inserted;
        try {
            mongoTemplate.insert(invoice);
            inserted = true;
        } catch (DuplicateKeyException raisedBefore) {
            inserted = false;
        }
        // Also after a duplicate: a copy that raised it but stopped before this step leaves the date unmoved.
        for (Membership membership : memberships) {
            advance(membership, periodStart);
        }
        if (!inserted) {
            return Optional.empty();
        }
        String invoiceId = invoice.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new InvoiceRaised(invoiceId)));
        return Optional.of(invoice);
    }

    private record Charges(List<InvoiceMaths.Charge> items, String currency) {}

    /** One line per membership at its plan's price here, less its discounts; the sign-up fee on its first invoice. */
    private Charges chargesFor(List<Membership> memberships, String locationId, boolean first) {
        List<InvoiceMaths.Charge> charges = new ArrayList<>();
        String currency = null;
        for (Membership membership : memberships) {
            MembershipPlan plan = mongoTemplate.findById(membership.getPlanId(), MembershipPlan.class);
            Member member = mongoTemplate.findById(membership.getMemberId(), Member.class);
            PlanPrice price = plan == null ? null : priceAt(plan, locationId);
            if (price == null || member == null) {
                log.warn("Membership {} has no price at {}; not billed", membership.getId(), locationId);
                continue;
            }
            currency = price.currency();
            String who = member.getName();
            charges.add(new InvoiceMaths.Charge(
                    InvoiceLine.MEMBERSHIP,
                    membership.getId(),
                    member.getId(),
                    plan.getName() + " for " + who,
                    price.amount(),
                    discountsFor(membership, plan)));
            // On the membership's first invoice: at joining, or when its trial ends.
            boolean firstInvoice = first || !billedBefore(membership.getId());
            if (firstInvoice && plan.getSignUpFee() != null && plan.getSignUpFee() > 0) {
                charges.add(new InvoiceMaths.Charge(
                        InvoiceLine.SIGN_UP_FEE,
                        membership.getId(),
                        member.getId(),
                        "Sign-up fee for " + who,
                        plan.getSignUpFee(),
                        List.of()));
            }
        }
        return new Charges(charges, currency);
    }

    /** Moves the next billing date on from the period just raised; a date already moved is left alone. */
    private void advance(Membership membership, LocalDate periodStart) {
        MembershipPlan plan = mongoTemplate.findById(membership.getPlanId(), MembershipPlan.class);
        LocalDate next = plan == null ? null : nextPeriod(plan, periodStart);
        Update update = next == null ? new Update().unset("nextBillingOn") : Update.update("nextBillingOn", next);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id")
                        .is(membership.getId())
                        .and("nextBillingOn")
                        .is(periodStart)),
                update.inc("version", 1),
                Membership.class);
    }

    /** @return the start of the period after {@code periodStart}, or null when the plan is paid once */
    static LocalDate nextPeriod(MembershipPlan plan, LocalDate periodStart) {
        if (!MembershipPlan.RECURRING.equals(plan.getKind()) || plan.getPeriod() == null) {
            return null;
        }
        return switch (plan.getPeriod()) {
            case MembershipPlan.WEEK -> periodStart.plusWeeks(1);
            case MembershipPlan.YEAR -> periodStart.plusYears(1);
            default -> periodStart.plusMonths(1);
        };
    }

    private List<Discount> discountsFor(Membership membership, MembershipPlan plan) {
        if (membership.getDiscountIds() == null || membership.getDiscountIds().isEmpty()) {
            return List.of();
        }
        List<Discount> applying = new ArrayList<>();
        for (String discountId : membership.getDiscountIds()) {
            Discount discount = mongoTemplate.findById(discountId, Discount.class);
            if (discount == null || !discount.coversPlan(plan.getId())) {
                continue;
            }
            long used = mongoTemplate.count(
                    Query.query(Criteria.where("discounts")
                            .elemMatch(Criteria.where("discountId")
                                    .is(discountId)
                                    .and("refId")
                                    .is(membership.getId()))),
                    Invoice.class);
            if (InvoiceMaths.stillApplies(discount, used)) {
                applying.add(discount);
            }
        }
        return applying;
    }

    private static PlanPrice priceAt(MembershipPlan plan, String locationId) {
        if (plan.getPrices() == null) {
            return null;
        }
        return plan.getPrices().stream()
                .filter(price -> locationId.equals(price.locationId()))
                .findFirst()
                .orElse(null);
    }

    private void charge(Invoice invoice, Instant now) {
        Payer payer = mongoTemplate.findById(invoice.getPayerId(), Payer.class);
        if (payer == null || payer.getDefaultPaymentMethodRef() == null) {
            // Nothing to charge is not a failed charge: the invoice waits, off the schedule, until a method is saved.
            log.info("Invoice {} waits: its payer has no saved payment method", invoice.getId());
            return;
        }
        PaymentRoute route = paymentAccounts.routeFor(invoice.getLocationId(), invoice.getTotal());
        String customer = route.stripeAccount() == null || payer.getProcessorCustomerRefs() == null
                ? null
                : payer.getProcessorCustomerRefs().get(customerKey(route));
        if (customer == null) {
            log.info("Invoice {} waits: its payer has no customer at {}", invoice.getId(), route.stripeAccount());
            return;
        }
        Payment payment = Payment.builder()
                .id(new ObjectId().toHexString())
                .invoiceId(invoice.getId())
                .payerId(invoice.getPayerId())
                .memberId(invoice.getLines().getFirst().memberId())
                .locationId(invoice.getLocationId())
                .processor(processor.name())
                .processorAccount(route.stripeAccount())
                .method(payer.getDefaultPaymentMethod())
                .amount(invoice.getTotal())
                .currency(invoice.getCurrency())
                .applicationFee(route.applicationFeeCents())
                .status(Payment.PENDING)
                .at(now)
                .version(0L)
                .build();
        mongoTemplate.insert(payment);
        ChargeResult result;
        try {
            result = processor.chargeOffSession(new ChargeRequest(
                    payment.getId(),
                    invoice.getId(),
                    invoice.getTotal(),
                    invoice.getCurrency(),
                    customer,
                    payer.getDefaultPaymentMethodRef(),
                    payer.getDefaultPaymentMethod(),
                    route,
                    "Membership from " + invoice.getPeriodStart()));
        } catch (PaymentProcessor.ProcessorException unreachable) {
            log.error("Charge for invoice {} failed: {}", invoice.getId(), unreachable.getMessage());
            result = new ChargeResult(ChargeResult.Outcome.FAILED, null, PROCESSOR_UNAVAILABLE);
        }
        Update stored = new Update().set("processorRef", result.processorRef()).inc("version", 1);
        if (result.outcome() == ChargeResult.Outcome.PROCESSING) {
            mongoTemplate.updateFirst(byId(payment.getId()), stored, Payment.class);
            mongoTemplate.updateFirst(
                    byId(invoice.getId()),
                    new Update()
                            .push("attempts", new ChargeAttempt(now, payment.getId(), ChargeAttempt.PENDING, null))
                            .unset("nextAttemptOn")
                            .inc("version", 1),
                    Invoice.class);
            return;
        }
        mongoTemplate.updateFirst(
                byId(payment.getId()),
                stored.set("status", Payment.FAILED).set("failureCode", result.failureCode()),
                Payment.class);
        String outcome = result.outcome() == ChargeResult.Outcome.ACTION_REQUIRED
                ? ChargeAttempt.ACTION_REQUIRED
                : ChargeAttempt.FAILED;
        recordFailure(invoice, payment.getId(), outcome, result.failureCode(), now);
        String paymentId = payment.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new PaymentFailed(paymentId)));
        if (outcome.equals(ChargeAttempt.ACTION_REQUIRED) && payer.getEmail() != null) {
            mail.send(BillingMail.confirmationNeeded(
                    payer.getEmail(), payer.getName(), invoice, properties.publicSiteUrl() + BILLING_PATH));
        }
    }

    /** Records a failed attempt, then schedules the next one or makes the invoice past due. */
    private void recordFailure(Invoice invoice, String paymentId, String outcome, String failureCode, Instant now) {
        Invoice after = mongoTemplate.findAndModify(
                byId(invoice.getId()),
                new Update()
                        .push("attempts", new ChargeAttempt(now, paymentId, outcome, failureCode))
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Invoice.class);
        if (after != null) {
            scheduleAfterFailure(after);
        }
    }

    private void scheduleAfterFailure(Invoice invoice) {
        long failed = invoice.getAttempts().stream()
                .filter(attempt -> !ChargeAttempt.PENDING.equals(attempt.outcome()))
                .count();
        List<Integer> days = settings(invoice.getLocationId()).getRetryDays();
        Optional<LocalDate> next = RetrySchedule.nextAttempt(invoice.getDueOn(), (int) failed, days);
        if (next.isPresent()) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id")
                            .is(invoice.getId())
                            .and("status")
                            .is(Invoice.OPEN)),
                    Update.update("nextAttemptOn", next.get()),
                    Invoice.class);
            return;
        }
        markPastDue(invoice);
    }

    private void markPastDue(Invoice invoice) {
        Invoice moved = mongoTemplate.findAndModify(
                Query.query(
                        Criteria.where("_id").is(invoice.getId()).and("status").is(Invoice.OPEN)),
                new Update()
                        .set("status", Invoice.PAST_DUE)
                        .unset("nextAttemptOn")
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Invoice.class);
        if (moved == null) {
            return;
        }
        for (String membershipId : moved.getMembershipIds()) {
            boolean changed = mongoTemplate
                            .updateFirst(
                                    Query.query(Criteria.where("_id")
                                            .is(membershipId)
                                            .and("state")
                                            .in(Membership.ACTIVE, Membership.CANCELLING, Membership.TRIAL)),
                                    new Update()
                                            .set("state", Membership.PAST_DUE)
                                            .set("pastDueSince", moved.getDueOn())
                                            .inc("version", 1),
                                    Membership.class)
                            .getModifiedCount()
                    > 0;
            if (changed) {
                transactions.executeWithoutResult(status -> events.publishEvent(new MembershipChanged(membershipId)));
            }
        }
        Payer payer = mongoTemplate.findById(moved.getPayerId(), Payer.class);
        String payerName = payer == null ? null : payer.getName();
        if (payer != null && payer.getEmail() != null) {
            mail.send(
                    BillingMail.pastDue(payer.getEmail(), payerName, moved, properties.publicSiteUrl() + BILLING_PATH));
        }
        for (String owner : ownerEmails()) {
            mail.send(BillingMail.pastDueToOwner(owner, payerName, moved));
        }
    }

    private List<String> ownerEmails() {
        Query owners = Query.query(
                Criteria.where("role").is(StaffRole.OWNER).and("state").is(StaffLoginState.ACTIVE));
        return mongoTemplate.find(owners, StaffLogin.class).stream()
                .map(StaffLogin::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();
    }

    private void methodSaved(LedgerEvent event, Instant now) {
        if (event.payerId() == null || event.methodRef() == null) {
            return;
        }
        Payer payer = mongoTemplate.findById(event.payerId(), Payer.class);
        if (payer == null) {
            log.warn("A saved method names payer {}, who is not here; ignored", event.payerId());
            return;
        }
        Query query = Query.query(Criteria.where("_id").is(payer.getId()));
        mongoTemplate.updateFirst(
                query,
                new Update()
                        .set("defaultPaymentMethodRef", event.methodRef())
                        .set("defaultPaymentMethod", event.method())
                        .inc("version", 1),
                Payer.class);
        chargeOpenFor(payer.getId(), now);
    }

    private void paymentSucceeded(LedgerEvent event, Instant now) {
        if (event.paymentId() == null) {
            return;
        }
        Payment payment = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(event.paymentId())
                        .and("processor")
                        .is(event.processor())
                        .and("status")
                        .is(Payment.PENDING)),
                new Update()
                        .set("status", Payment.SUCCEEDED)
                        .set("processorRef", event.processorRef())
                        .set("at", now)
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Payment.class);
        if (payment == null || payment.getInvoiceId() == null) {
            return;
        }
        Invoice paid = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(payment.getInvoiceId())
                        .and("status")
                        .in(Invoice.OPEN, Invoice.PAST_DUE, Invoice.DRAFT)),
                new Update().set("status", Invoice.PAID).unset("nextAttemptOn").inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Invoice.class);
        String paymentId = payment.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new PaymentSucceeded(paymentId)));
        if (paid == null || paid.deskSale()) {
            // A desk sale's receipt is the desk's to send (#9252).
            return;
        }
        for (String membershipId : paid.getMembershipIds()) {
            reinstate(membershipId);
        }
        Payer payer = mongoTemplate.findById(paid.getPayerId(), Payer.class);
        if (payer != null && payer.getEmail() != null) {
            mail.send(BillingMail.receipt(payer.getEmail(), payer.getName(), paid, memberNames(paid)));
        }
    }

    /** A past-due membership is active again once none of its invoices is past due. */
    private void reinstate(String membershipId) {
        boolean stillOwing = mongoTemplate.exists(
                Query.query(Criteria.where("membershipIds")
                        .is(membershipId)
                        .and("status")
                        .is(Invoice.PAST_DUE)),
                Invoice.class);
        if (stillOwing) {
            return;
        }
        boolean changed = mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(membershipId)
                                        .and("state")
                                        .is(Membership.PAST_DUE)),
                                new Update()
                                        .set("state", Membership.ACTIVE)
                                        .unset("pastDueSince")
                                        .inc("version", 1),
                                Membership.class)
                        .getModifiedCount()
                > 0;
        if (changed) {
            transactions.executeWithoutResult(status -> events.publishEvent(new MembershipChanged(membershipId)));
        }
    }

    private void paymentFailed(LedgerEvent event, Instant now) {
        if (event.paymentId() == null) {
            return;
        }
        Payment payment = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(event.paymentId())
                        .and("processor")
                        .is(event.processor())
                        .and("status")
                        .is(Payment.PENDING)),
                new Update()
                        .set("status", Payment.FAILED)
                        .set("failureCode", event.failureCode())
                        .set("processorRef", event.processorRef())
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Payment.class);
        if (payment == null || payment.getInvoiceId() == null) {
            return;
        }
        String paymentId = payment.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new PaymentFailed(paymentId)));
        Invoice invoice = mongoTemplate.findById(payment.getInvoiceId(), Invoice.class);
        if (invoice == null || !Invoice.OPEN.equals(invoice.getStatus())) {
            return;
        }
        List<ChargeAttempt> attempts = new ArrayList<>(invoice.getAttempts());
        boolean replaced = false;
        for (int index = 0; index < attempts.size(); index++) {
            ChargeAttempt attempt = attempts.get(index);
            if (payment.getId().equals(attempt.paymentId()) && ChargeAttempt.PENDING.equals(attempt.outcome())) {
                attempts.set(
                        index,
                        new ChargeAttempt(
                                attempt.at(), attempt.paymentId(), ChargeAttempt.FAILED, event.failureCode()));
                replaced = true;
            }
        }
        if (!replaced) {
            attempts.add(new ChargeAttempt(now, payment.getId(), ChargeAttempt.FAILED, event.failureCode()));
        }
        Invoice after = mongoTemplate.findAndModify(
                Query.query(
                        Criteria.where("_id").is(invoice.getId()).and("version").is(invoice.getVersion())),
                new Update().set("attempts", attempts).inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Invoice.class);
        if (after != null) {
            scheduleAfterFailure(after);
        }
    }

    /**
     * Takes the invoice off the run's schedule while its payer pays it on the hosted page.
     *
     * @return false when another write got there first
     */
    boolean claimForHostedPayment(Invoice invoice) {
        return mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(invoice.getId())
                                        .and("version")
                                        .is(invoice.getVersion())),
                                new Update().unset("nextAttemptOn").inc("version", 1),
                                Invoice.class)
                        .getModifiedCount()
                > 0;
    }

    /**
     * The hosted page expired unpaid. The payment fails without counting as a charge attempt, and an open invoice goes
     * back on its retry schedule. A first invoice with no attempt yet waits for the saved method, as before.
     */
    private void paymentAbandoned(LedgerEvent event) {
        Payment payment = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(event.paymentId())
                        .and("processor")
                        .is(event.processor())
                        .and("status")
                        .is(Payment.PENDING)),
                new Update()
                        .set("status", Payment.FAILED)
                        .set("failureCode", event.failureCode())
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Payment.class);
        if (payment != null && payment.getInvoiceId() != null) {
            backOnSchedule(payment.getInvoiceId());
        }
    }

    /** Puts an open invoice that has been tried before back on its retry schedule. */
    void backOnSchedule(String invoiceId) {
        Invoice invoice = mongoTemplate.findById(invoiceId, Invoice.class);
        boolean triedBefore = invoice != null
                && invoice.getAttempts().stream().anyMatch(attempt -> !ChargeAttempt.PENDING.equals(attempt.outcome()));
        if (invoice != null && Invoice.OPEN.equals(invoice.getStatus()) && triedBefore) {
            scheduleAfterFailure(invoice);
        }
    }

    private boolean billedBefore(String membershipId) {
        return mongoTemplate.exists(Query.query(Criteria.where("membershipIds").is(membershipId)), Invoice.class);
    }

    boolean pendingPayment(String invoiceId) {
        return mongoTemplate.exists(
                Query.query(
                        Criteria.where("invoiceId").is(invoiceId).and("status").is(Payment.PENDING)),
                Payment.class);
    }

    private Map<String, String> memberNames(Invoice invoice) {
        Map<String, String> names = new LinkedHashMap<>();
        for (InvoiceLine line : invoice.getLines()) {
            if (line.memberId() != null && !names.containsKey(line.memberId())) {
                Member member = mongoTemplate.findById(line.memberId(), Member.class);
                if (member != null) {
                    names.put(member.getId(), member.getName());
                }
            }
        }
        return names;
    }

    /** @return the invoices that hold a line for {@code memberId}, oldest period first */
    List<Invoice> invoicesOfMember(String memberId) {
        Query query = Query.query(Criteria.where("lines.memberId").is(memberId));
        List<Invoice> invoices = new ArrayList<>(mongoTemplate.find(query, Invoice.class));
        invoices.sort(Comparator.comparing(Invoice::getPeriodStart).thenComparing(Invoice::getId));
        return invoices;
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("_id").is(id));
    }
}
