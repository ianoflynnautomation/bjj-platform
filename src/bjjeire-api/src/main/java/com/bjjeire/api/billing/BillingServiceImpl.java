package com.bjjeire.api.billing;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.billing.BillingDtos.ApplyDiscountCommand;
import com.bjjeire.api.billing.BillingDtos.BillingHistoryDto;
import com.bjjeire.api.billing.BillingDtos.BillingPaymentDto;
import com.bjjeire.api.billing.BillingDtos.BillingRefundCommand;
import com.bjjeire.api.billing.BillingDtos.BillingRefundDto;
import com.bjjeire.api.billing.BillingDtos.BillingSettingsDto;
import com.bjjeire.api.billing.BillingDtos.DiscountDto;
import com.bjjeire.api.billing.BillingDtos.HostedPageDto;
import com.bjjeire.api.billing.BillingDtos.InvoiceDto;
import com.bjjeire.api.billing.BillingDtos.MembershipDiscountsDto;
import com.bjjeire.api.billing.BillingDtos.MyBillingDto;
import com.bjjeire.api.billing.BillingDtos.SaveBillingSettingsCommand;
import com.bjjeire.api.billing.BillingDtos.SaveDiscountCommand;
import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.PaymentAccounts;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Gym billing's use cases. The ledger rules live in {@link BillingLedger}. */
@Service
public class BillingServiceImpl implements BillingService {
    private static final int MAX_TAX_RATE = 10_000;

    private final MongoTemplate mongoTemplate;
    private final BillingLedger ledger;
    private final PaymentProcessor processor;
    private final PaymentAccounts paymentAccounts;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final AuditRecorder auditRecorder;
    private final BjjEireProperties properties;
    private final Clock clock;

    /** Wires the collaborators. */
    public BillingServiceImpl(
            MongoTemplate mongoTemplate,
            BillingLedger ledger,
            PaymentProcessor processor,
            PaymentAccounts paymentAccounts,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            AuditRecorder auditRecorder,
            BjjEireProperties properties,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.ledger = ledger;
        this.processor = processor;
        this.paymentAccounts = paymentAccounts;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.auditRecorder = auditRecorder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void requirePaymentAccount(String locationId) {
        ledger.requireRoute(locationId, 0);
    }

    @Override
    public Optional<Discount> discountForJoin(String code, String planId) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        Discount discount = mongoTemplate.findOne(
                Query.query(Criteria.where("code")
                        .is(normalCode(code))
                        .and("active")
                        .is(true)),
                Discount.class);
        if (discount == null || !discount.coversPlan(planId)) {
            throw ApiProblems.validation("DiscountCode", "That code is not one we know.", "DISCOUNT_UNKNOWN");
        }
        return Optional.of(discount);
    }

    @Override
    public HostedPageDto startSetup(Payer payer, String locationId, String successUrl, String cancelUrl) {
        PaymentRoute route = ledger.requireRoute(locationId, 0);
        try {
            String customer = ledger.customerFor(payer, route);
            PaymentProcessor.HostedSession session = processor.setupPaymentMethod(new PaymentProcessor.SetupRequest(
                    payer.getId(),
                    customer,
                    locationGuard.requireUsable(locationId, locationId).currency(),
                    ledger.settings(locationId).getMethods(),
                    route,
                    successUrl,
                    cancelUrl));
            return new HostedPageDto(session.url());
        } catch (PaymentProcessor.ProcessorException unreachable) {
            throw ApiProblems.serviceUnavailable("The payment provider could not be reached. Try again.");
        }
    }

    @Override
    public Optional<String> raiseFirst(List<Membership> memberships) {
        return ledger.raiseFirst(memberships, clock.instant()).map(Invoice::getId);
    }

    @Override
    public Optional<String> raiseCharge(OneOffCharge charge) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(locationGuard.zoneOf(charge.locationId())).toLocalDate();
        return ledger.raiseOneOff(charge, today, now);
    }

    @Override
    public boolean voidCharge(String kind, String refId) {
        return ledger.voidOneOff(kind, refId);
    }

    @Override
    public DeskInvoice raiseDesk(DeskCharge charge) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(locationGuard.zoneOf(charge.locationId())).toLocalDate();
        Invoice invoice = ledger.raiseDesk(charge, today, now);
        return new DeskInvoice(
                invoice.getId(), List.copyOf(invoice.getLines()), invoice.getTaxTotal(), invoice.getTotal());
    }

    @Override
    public boolean voidDesk(String invoiceId) {
        return ledger.voidDesk(invoiceId);
    }

    @Override
    public void payDeskCash(String invoiceId, String paymentId) {
        Invoice invoice = requireDesk(invoiceId);
        String staff = StaffAccess.current().map(StaffAccess::staffLoginId).orElse(null);
        if (!ledger.payDeskCash(invoice, paymentId, staff, clock.instant())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This sale is already paid or cancelled.");
        }
        auditRecorder.record(AuditAction.PaymentRecorded, Payment.ENTITY_NAME, paymentId, 1);
    }

    @Override
    public void startDeskCard(String invoiceId, String paymentId, String readerRef) {
        ledger.startDeskCard(requireDesk(invoiceId), paymentId, readerRef, clock.instant());
    }

    @Override
    public boolean cancelDeskCard(String paymentId, String readerRef) {
        return ledger.cancelDeskCard(paymentId, readerRef);
    }

    @Override
    public PaymentProcessor.ReaderInfo readReader(String locationId, String readerRef) {
        PaymentRoute route = ledger.requireRoute(locationId, 0);
        try {
            return processor.readReader(readerRef, route);
        } catch (PaymentProcessor.ProcessorException unknown) {
            throw ApiProblems.validation(
                    "ProcessorRef",
                    "We could not find that reader on your payment account. Check its id and that it is registered.",
                    "READER_UNKNOWN");
        }
    }

    @Override
    public DeskFigures deskFigures(List<String> invoiceIds) {
        return ledger.deskFigures(invoiceIds);
    }

    private Invoice requireDesk(String invoiceId) {
        Invoice invoice = mongoTemplate.findById(invoiceId, Invoice.class);
        if (invoice == null || !invoice.deskSale()) {
            throw ApiProblems.notFound();
        }
        return invoice;
    }

    @Override
    public BillingHistoryDto history(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        locationGuard.requireReach(member.getHomeLocationId());
        List<Invoice> invoices = ledger.invoicesOfMember(memberId);
        List<String> invoiceIds = invoices.stream().map(Invoice::getId).toList();
        Query paymentQuery = Query.query(new Criteria()
                .orOperator(
                        Criteria.where("invoiceId").in(invoiceIds),
                        Criteria.where("memberId").is(memberId).and("invoiceId").isNull()));
        paymentQuery.with(Sort.by("at", "_id"));
        List<Payment> payments = mongoTemplate.find(paymentQuery, Payment.class);
        List<String> paymentIds = payments.stream().map(Payment::getId).toList();
        Query refundQuery = Query.query(Criteria.where("paymentId").in(paymentIds));
        refundQuery.with(Sort.by("at", "_id"));
        List<Refund> refunds = mongoTemplate.find(refundQuery, Refund.class);
        return new BillingHistoryDto(
                memberId,
                invoices.stream().map(BillingServiceImpl::toDto).toList(),
                payments.stream().map(BillingServiceImpl::toDto).toList(),
                refunds.stream().map(BillingServiceImpl::toDto).toList());
    }

    @Override
    public BillingRefundDto refund(String paymentId, BillingRefundCommand command) {
        Payment payment = mongoTemplate.findById(paymentId, Payment.class);
        if (payment == null) {
            throw ApiProblems.notFound();
        }
        locationGuard.requireReach(payment.getLocationId());
        if (!Payment.SUCCEEDED.equals(payment.getStatus())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Only a payment that went through can be refunded.");
        }
        if (!ledger.reserveRefund(payment, command.amount())) {
            throw ApiProblems.validation("Amount", "That is more than is left of the payment.", "REFUND_TOO_LARGE");
        }
        Refund refund = Refund.builder()
                .id(new ObjectId().toHexString())
                .paymentId(paymentId)
                .invoiceId(payment.getInvoiceId())
                .locationId(payment.getLocationId())
                .amount(command.amount())
                .currency(payment.getCurrency())
                .reason(command.reason())
                .byStaffId(StaffAccess.current().map(StaffAccess::staffLoginId).orElse(null))
                .status(Refund.PENDING)
                .at(clock.instant())
                .version(0L)
                .build();
        mongoTemplate.insert(refund);
        if (Payment.PROCESSOR_NONE.equals(payment.getProcessor())) {
            // Given back by hand, as it was taken.
            ledger.refundSettled(refund.getId(), Refund.SUCCEEDED, null);
        } else {
            refundAtProcessor(payment, refund);
        }
        auditRecorder.record(AuditAction.Create, Refund.ENTITY_NAME, refund.getId(), 1);
        return toDto(mongoTemplate.findById(refund.getId(), Refund.class));
    }

    private void refundAtProcessor(Payment payment, Refund refund) {
        PaymentRoute route = paymentAccounts.refundRoute(payment.getProcessorAccount(), payment.getLocationId());
        PaymentProcessor.RefundResult result;
        try {
            result = processor.refund(new PaymentProcessor.RefundRequest(
                    refund.getId(), payment.getProcessorRef(), refund.getAmount(), route));
        } catch (PaymentProcessor.ProcessorException unreachable) {
            ledger.refundSettled(refund.getId(), Refund.FAILED, null);
            throw ApiProblems.serviceUnavailable("The payment provider could not be reached. Try again.");
        }
        if (PaymentProcessor.RefundResult.FAILED.equals(result.status())) {
            // A refusal moves no money, so it settles now and frees the amount.
            ledger.refundSettled(refund.getId(), Refund.FAILED, result.processorRef());
            return;
        }
        // Even an answer of "succeeded" waits for the processor's refund event (ADR-0033): only that confirms.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(refund.getId())),
                Update.update("processorRef", result.processorRef()),
                Refund.class);
    }

    @Override
    public List<DiscountDto> discounts() {
        return mongoTemplate.find(new Query().with(Sort.by("name")), Discount.class).stream()
                .map(BillingServiceImpl::toDto)
                .toList();
    }

    @Override
    public DiscountDto createDiscount(SaveDiscountCommand command) {
        Discount discount =
                Discount.builder().id(new ObjectId().toHexString()).version(0L).build();
        fill(discount, command);
        try {
            mongoTemplate.insert(discount);
        } catch (DuplicateKeyException taken) {
            throw codeTaken();
        }
        auditRecorder.record(AuditAction.Create, Discount.ENTITY_NAME, discount.getId(), 1);
        return toDto(discount);
    }

    @Override
    public DiscountDto updateDiscount(String id, SaveDiscountCommand command) {
        Discount discount = mongoTemplate.findById(id, Discount.class);
        if (discount == null) {
            throw ApiProblems.notFound();
        }
        Versions.requireMatch(command.version(), discount.getVersion());
        fill(discount, command);
        discount.setVersion(discount.getVersion() + 1);
        try {
            mongoTemplate.save(discount);
        } catch (DuplicateKeyException taken) {
            throw codeTaken();
        }
        auditRecorder.record(AuditAction.Update, Discount.ENTITY_NAME, discount.getId(), 1);
        return toDto(discount);
    }

    @Override
    public MembershipDiscountsDto applyDiscount(String membershipId, ApplyDiscountCommand command) {
        Membership membership = mongoTemplate.findById(membershipId, Membership.class);
        if (membership == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.BILLING, membership.getSoldAtLocationId());
        locationGuard.requireReach(membership.getSoldAtLocationId());
        Discount discount = mongoTemplate.findById(command.discountId(), Discount.class);
        if (discount == null || !discount.isActive()) {
            throw ApiProblems.validation("DiscountId", "That discount is not one we know.", "DISCOUNT_UNKNOWN");
        }
        if (!discount.coversPlan(membership.getPlanId())) {
            throw ApiProblems.validation(
                    "DiscountId", "That discount is not for this membership's plan.", "DISCOUNT_NOT_FOR_PLAN");
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(membershipId)),
                new Update().addToSet("discountIds", discount.getId()).inc("version", 1),
                Membership.class);
        auditRecorder.record(AuditAction.Update, Membership.ENTITY_NAME, membershipId, 1);
        Membership after = mongoTemplate.findById(membershipId, Membership.class);
        return new MembershipDiscountsDto(membershipId, List.copyOf(after.getDiscountIds()));
    }

    @Override
    public BillingSettingsDto settings(String locationId) {
        locationGuard.requireUsable(locationId, locationId);
        return toDto(ledger.settings(locationId));
    }

    @Override
    public BillingSettingsDto saveSettings(String locationId, SaveBillingSettingsCommand command) {
        locationGuard.requireOpen(locationId);
        if (!RetrySchedule.valid(command.retryDays())) {
            throw ApiProblems.validation(
                    "RetryDays", "Use up to ten rising days between 1 and 30.", "RETRY_DAYS_INVALID");
        }
        for (String method : command.methods()) {
            if (!Payment.ONLINE_METHODS.contains(method)) {
                throw ApiProblems.validation(
                        "Methods", "Choose card, wallet, or a bank debit.", "METHOD_NOT_SUPPORTED");
            }
        }
        Map<String, Integer> rates = command.taxRates() == null ? Map.of() : command.taxRates();
        Set<String> kinds = Set.of(
                InvoiceLine.MEMBERSHIP,
                InvoiceLine.SIGN_UP_FEE,
                InvoiceLine.PRIVATE_LESSON,
                InvoiceLine.LATE_FEE,
                InvoiceLine.SALE);
        for (Map.Entry<String, Integer> rate : rates.entrySet()) {
            if (!kinds.contains(rate.getKey())
                    || rate.getValue() == null
                    || rate.getValue() < 0
                    || rate.getValue() > MAX_TAX_RATE) {
                throw ApiProblems.validation(
                        "TaxRates", "Give a rate between 0 and 100% for each kind of charge.", "TAX_RATE_INVALID");
            }
        }
        BillingSettings current = ledger.settings(locationId);
        BillingSettings next = BillingSettings.builder()
                .id(locationId)
                .pricesIncludeTax(command.pricesIncludeTax())
                .taxRates(new LinkedHashMap<>(rates))
                .retryDays(new ArrayList<>(command.retryDays()))
                .methods(new ArrayList<>(new LinkedHashSet<>(command.methods())))
                .version(current.getVersion() + 1)
                .build();
        mongoTemplate.save(next);
        auditRecorder.record(AuditAction.Update, BillingSettings.ENTITY_NAME, locationId, 1);
        return toDto(next);
    }

    @Override
    public MyBillingDto mine(String athleteId) {
        Payer payer = payerOf(athleteId);
        if (payer == null) {
            return new MyBillingDto(null, null, List.of(), List.of());
        }
        Query invoiceQuery = Query.query(Criteria.where("payerId").is(payer.getId()));
        List<Invoice> invoices = new ArrayList<>(mongoTemplate.find(invoiceQuery, Invoice.class));
        invoices.sort(Comparator.comparing(Invoice::getPeriodStart).thenComparing(Invoice::getId));
        Query paymentQuery = Query.query(Criteria.where("payerId").is(payer.getId()));
        paymentQuery.with(Sort.by("at", "_id"));
        return new MyBillingDto(
                payer.getId(),
                payer.getDefaultPaymentMethod(),
                invoices.stream().map(BillingServiceImpl::toDto).toList(),
                mongoTemplate.find(paymentQuery, Payment.class).stream()
                        .map(BillingServiceImpl::toDto)
                        .toList());
    }

    @Override
    public HostedPageDto updateMyPaymentMethod(String athleteId) {
        Payer payer = requirePayer(athleteId);
        String locationId = locationOf(payer);
        featureGuard.require(FeatureFlag.BILLING, locationId);
        String back = properties.publicSiteUrl() + BillingLedger.BILLING_PATH;
        return startSetup(payer, locationId, back + "?saved=1", back);
    }

    @Override
    public HostedPageDto payMyInvoice(String athleteId, String invoiceId) {
        Payer payer = requirePayer(athleteId);
        Invoice invoice = mongoTemplate.findById(invoiceId, Invoice.class);
        if (invoice == null || !payer.getId().equals(invoice.getPayerId())) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.BILLING, invoice.getLocationId());
        if (!Invoice.OPEN.equals(invoice.getStatus()) && !Invoice.PAST_DUE.equals(invoice.getStatus())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This invoice has nothing left to pay.");
        }
        if (ledger.pendingPayment(invoice.getId())) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "A payment for this invoice is already under way. Finish it or wait.");
        }
        PaymentRoute route = ledger.requireRoute(invoice.getLocationId(), invoice.getTotal());
        if (!ledger.claimForHostedPayment(invoice)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "The invoice changed. Try again.");
        }
        Payment payment = Payment.builder()
                .id(new ObjectId().toHexString())
                .invoiceId(invoice.getId())
                .payerId(payer.getId())
                .memberId(invoice.getLines().getFirst().memberId())
                .locationId(invoice.getLocationId())
                .processor(processor.name())
                .processorAccount(route.stripeAccount())
                .method(Payment.CARD)
                .amount(invoice.getTotal())
                .currency(invoice.getCurrency())
                .applicationFee(route.applicationFeeCents())
                .status(Payment.PENDING)
                .at(clock.instant())
                .version(0L)
                .build();
        try {
            String customer = ledger.customerFor(payer, route);
            mongoTemplate.insert(payment);
            PaymentProcessor.HostedSession session =
                    processor.startHostedPayment(new PaymentProcessor.HostedPaymentRequest(
                            payment.getId(),
                            invoice.getId(),
                            invoice.getTotal(),
                            invoice.getCurrency(),
                            customer,
                            route,
                            "Membership from " + invoice.getPeriodStart(),
                            properties.publicSiteUrl() + BillingLedger.BILLING_PATH));
            return new HostedPageDto(session.url());
        } catch (PaymentProcessor.ProcessorException unreachable) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(payment.getId())),
                    Update.update("status", Payment.FAILED).set("failureCode", BillingLedger.PROCESSOR_UNAVAILABLE),
                    Payment.class);
            ledger.backOnSchedule(invoice.getId());
            throw ApiProblems.serviceUnavailable("The payment provider could not be reached. Try again.");
        }
    }

    private Payer payerOf(String athleteId) {
        if (athleteId == null) {
            return null;
        }
        Payer payer =
                mongoTemplate.findOne(Query.query(Criteria.where("athleteId").is(athleteId)), Payer.class);
        if (payer != null) {
            return payer;
        }
        Member member = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
        if (member == null) {
            return null;
        }
        return mongoTemplate.findOne(Query.query(Criteria.where("memberId").is(member.getId())), Payer.class);
    }

    private Payer requirePayer(String athleteId) {
        Payer payer = payerOf(athleteId);
        if (payer == null) {
            throw ApiProblems.notFound();
        }
        return payer;
    }

    /** The location the payer's members joined at; a family joins at one. */
    private String locationOf(Payer payer) {
        List<String> memberIds = payer.getMemberIds() == null ? List.of() : payer.getMemberIds();
        Membership membership = mongoTemplate.findOne(
                Query.query(Criteria.where("memberId")
                        .in(memberIds)
                        .and("billingMode")
                        .is(Membership.PROCESSOR)),
                Membership.class);
        if (membership == null) {
            throw ApiProblems.notFound();
        }
        return membership.getSoldAtLocationId();
    }

    private void fill(Discount discount, SaveDiscountCommand command) {
        String kind = command.kind();
        if (!Discount.PERCENT.equals(kind) && !Discount.AMOUNT.equals(kind)) {
            throw ApiProblems.validation("Kind", "Choose a percentage or an amount.", "DISCOUNT_KIND_INVALID");
        }
        if (Discount.PERCENT.equals(kind) && command.value() > MAX_TAX_RATE) {
            throw ApiProblems.validation("Value", "A percentage is at most 100%.", "DISCOUNT_VALUE_INVALID");
        }
        List<String> planIds = command.planIds() == null ? List.of() : List.copyOf(command.planIds());
        for (String planId : planIds) {
            if (!mongoTemplate.exists(Query.query(Criteria.where("_id").is(planId)), MembershipPlan.class)) {
                throw ApiProblems.validation("PlanIds", "Choose plans that exist.", "PLAN_UNKNOWN");
            }
        }
        discount.setName(command.name().trim());
        discount.setCode(command.code() == null || command.code().isBlank() ? null : normalCode(command.code()));
        discount.setKind(kind);
        discount.setValue(command.value());
        discount.setPeriods(command.periods());
        discount.setPlanIds(new ArrayList<>(planIds));
        discount.setActive(command.active());
    }

    private static String normalCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static ResponseStatusException codeTaken() {
        return ApiProblems.validation("Code", "Another discount uses that code.", "DISCOUNT_CODE_TAKEN");
    }

    static InvoiceDto toDto(Invoice invoice) {
        return new InvoiceDto(
                invoice.getId(),
                invoice.getPayerId(),
                invoice.getLocationId(),
                invoice.getPeriodStart(),
                invoice.getDueOn(),
                invoice.getIssuedAt(),
                invoice.getStatus(),
                List.copyOf(invoice.getLines()),
                List.copyOf(invoice.getDiscounts()),
                invoice.getTaxTotal(),
                invoice.getTotal(),
                invoice.getRefunded(),
                invoice.getCurrency(),
                List.copyOf(invoice.getAttempts()),
                invoice.getNextAttemptOn());
    }

    static BillingPaymentDto toDto(Payment payment) {
        return new BillingPaymentDto(
                payment.getId(),
                payment.getInvoiceId(),
                payment.getMembershipId(),
                payment.getMemberId(),
                payment.getLocationId(),
                payment.getProcessor(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getFailureCode(),
                payment.getAt());
    }

    static BillingRefundDto toDto(Refund refund) {
        return new BillingRefundDto(
                refund.getId(),
                refund.getPaymentId(),
                refund.getInvoiceId(),
                refund.getAmount(),
                refund.getCurrency(),
                refund.getReason(),
                refund.getStatus(),
                refund.getAt());
    }

    static DiscountDto toDto(Discount discount) {
        return new DiscountDto(
                discount.getId(),
                discount.getName(),
                discount.getCode(),
                discount.getKind(),
                discount.getValue(),
                discount.getPeriods(),
                discount.getPlanIds() == null ? List.of() : List.copyOf(discount.getPlanIds()),
                discount.isActive(),
                discount.getVersion());
    }

    static BillingSettingsDto toDto(BillingSettings settings) {
        return new BillingSettingsDto(
                settings.getId(),
                settings.isPricesIncludeTax(),
                settings.getTaxRates() == null ? Map.of() : Map.copyOf(settings.getTaxRates()),
                settings.getRetryDays() == null ? List.of() : List.copyOf(settings.getRetryDays()),
                settings.getMethods() == null ? List.of() : List.copyOf(settings.getMethods()),
                settings.getVersion());
    }
}
