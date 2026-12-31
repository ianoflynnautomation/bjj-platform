package com.bjjeire.api.order;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.order.ShopPaymentGateway.PaymentGatewayException;
import com.bjjeire.api.order.ShopPaymentGateway.RefundResult;
import com.bjjeire.api.order.ShopPaymentGateway.ShopRefundRequest;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.PaymentAccounts;
import com.bjjeire.api.product.StockLedger;
import com.bjjeire.api.product.StockLedger.StockLine;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Mongo and Stripe implementation of {@link OrderAdminService}.
 *
 * <p>A refund is saved first, with the order {@code REFUNDED} and its refund {@code PENDING}, and only then asked of
 * Stripe under {@code order-refund-<orderId>-<attempt>}, as registration's cancellations are. A crash in between leaves
 * a pending refund the organiser's next attempt completes under the same key, and Stripe's idempotency makes that
 * repeat return the same refund, never a second one (FR-012). A refund Stripe failed is retried under the next
 * attempt's key, because a reused key only replays Stripe's first answer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderAdminServiceImpl implements OrderAdminService {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"));
    private static final List<OrderRefundStatus> UNSETTLED =
            List.of(OrderRefundStatus.PENDING, OrderRefundStatus.FAILED);

    private final MongoTemplate mongoTemplate;
    private final StockLedger ledger;
    private final ShopPaymentGateway paymentGateway;
    private final OrderMailSender mailSender;
    private final OrderMetrics metrics;
    private final AuditInfoProvider auditInfoProvider;
    private final AuditRecorder auditRecorder;
    private final UriService uriService;
    private final com.bjjeire.api.config.BjjEireProperties properties;
    private final LocationGuard locationGuard;
    private final PaymentAccounts paymentAccounts;

    /** The order in the account (FR-015); null for a released order (#7025). */
    private String link(MerchOrder order) {
        return OrderMails.accountLink(properties.publicSiteUrl(), order);
    }

    // ---- Orders list ----------------------------------------------------------------------------------------------

    @Override
    public PagedResponse<AdminOrderDto> list(
            OrderStatus status,
            Collection<OrderRefundStatus> refundStatuses,
            PaginationRequest paginationRequest,
            String basePath) {
        Query query = Query.query(filter(status, refundStatuses));
        long totalItems = mongoTemplate.count(query, MerchOrder.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), NEWEST_FIRST));
        List<AdminOrderDto> orders = mongoTemplate.find(query, MerchOrder.class).stream()
                .map(this::view)
                .toList();
        return PagedResponses.withNavigationLinks(
                PagedResponses.of(orders, paginationRequest, totalItems), uriService, basePath);
    }

    @Override
    public String exportCsv(OrderStatus status, Collection<OrderRefundStatus> refundStatuses) {
        Query query = Query.query(filter(status, refundStatuses)).with(NEWEST_FIRST);
        return OrderCsv.write(mongoTemplate.find(query, MerchOrder.class).stream()
                .map(this::view)
                .toList());
    }

    @Override
    public OrderAdminSummaryDto summary() {
        return new OrderAdminSummaryDto(
                mongoTemplate.count(Query.query(filter(OrderStatus.CONFIRMED, List.of())), MerchOrder.class),
                mongoTemplate.count(Query.query(filter(null, UNSETTLED)), MerchOrder.class));
    }

    /** The list's filter. The overview's counts use the same one, so a count and its list always agree (FR-008). */
    private Criteria filter(OrderStatus status, Collection<OrderRefundStatus> refundStatuses) {
        Criteria criteria =
                status == null ? new Criteria() : Criteria.where("status").is(status);
        if (refundStatuses != null && !refundStatuses.isEmpty()) {
            criteria = criteria.and("refund.status").in(refundStatuses);
        }
        // A manager or front desk sees only their locations' orders and counts (spec 007 #9102).
        Criteria reach = locationGuard.reachableCriteria("locationId");
        return reach == null ? criteria : new Criteria().andOperator(criteria, reach);
    }

    /**
     * The order as the caller may see it: front desk gets the delivery name, address and items but no email, phone or
     * money (spec 007 FR-001b, #9107). The CSV is written from the same view.
     */
    private AdminOrderDto view(MerchOrder order) {
        AdminOrderDto dto = toDto(order);
        if (StaffAccess.current().map(StaffAccess::seesPersonalDetails).orElse(true)) {
            return dto;
        }
        DeliveryAddressDto address = dto.address() == null
                ? null
                : new DeliveryAddressDto(
                        dto.address().name(),
                        dto.address().line1(),
                        dto.address().line2(),
                        dto.address().town(),
                        dto.address().county(),
                        dto.address().postcode(),
                        dto.address().country(),
                        null);
        return new AdminOrderDto(
                dto.id(),
                dto.number(),
                dto.status(),
                dto.createdAt(),
                dto.paidAt(),
                dto.lines().stream().map(OrderAdminServiceImpl::withoutPrices).toList(),
                null,
                null,
                null,
                dto.currency(),
                null,
                address,
                dto.paymentStatus(),
                dto.paymentUnconfirmed(),
                withoutAmount(dto.refund()),
                dto.dispatch(),
                dto.releasedAt(),
                null,
                null,
                dto.channel());
    }

    private static OrderLineDto withoutPrices(OrderLineDto line) {
        return new OrderLineDto(
                line.productId(),
                line.productName(),
                line.kind(),
                line.sizeId(),
                line.quantity(),
                null,
                null,
                line.photo());
    }

    /** Stripe's own failure message goes too: it can name the amount or the account. */
    private static AdminOrderRefundDto withoutAmount(AdminOrderRefundDto refund) {
        return refund == null
                ? null
                : new AdminOrderRefundDto(
                        refund.status(), null, refund.attempts(), refund.requestedAt(), refund.completedAt(), null);
    }

    // ---- Dispatch -------------------------------------------------------------------------------------------------

    @Override
    public Optional<AdminOrderDto> dispatch(String id, DispatchCommand command) {
        MerchOrder order = mongoTemplate.findById(id, MerchOrder.class);
        if (order == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(order.getLocationId());
        if (order.getStatus() == OrderStatus.DISPATCHED) {
            return Optional.of(view(order));
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw notConfirmed();
        }
        String tracking = command == null ? null : command.trackingReference();
        MerchOrder dispatched = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(id).and("status").is(OrderStatus.CONFIRMED)),
                new Update()
                        .set("status", OrderStatus.DISPATCHED)
                        .set(
                                "dispatch",
                                OrderDispatch.builder()
                                        .dispatchedAt(auditInfoProvider.currentInstant())
                                        .trackingReference(
                                                tracking == null || tracking.isBlank() ? null : tracking.trim())
                                        .by(auditInfoProvider.currentUser())
                                        .build()),
                FindAndModifyOptions.options().returnNew(true),
                MerchOrder.class);
        if (dispatched == null) {
            // Another tab dispatched or refunded it a moment ago.
            MerchOrder current = mongoTemplate.findById(id, MerchOrder.class);
            if (current != null && current.getStatus() == OrderStatus.DISPATCHED) {
                return Optional.of(view(current));
            }
            throw notConfirmed();
        }
        auditRecorder.record(AuditAction.Update, MerchOrder.ENTITY_NAME, id, 1);
        log.info("Order {} dispatched", id);
        mailSender.send(OrderMails.dispatched(dispatched, link(dispatched)));
        return Optional.of(view(dispatched));
    }

    private static RuntimeException notConfirmed() {
        return ApiProblems.conflict(
                ProblemTypes.ORDER_NOT_CONFIRMED, "Only a paid order waiting to be sent can be marked dispatched.");
    }

    // ---- Refund ---------------------------------------------------------------------------------------------------

    @Override
    public Optional<AdminOrderDto> refund(String id, RefundCommand command) {
        MerchOrder order = mongoTemplate.findById(id, MerchOrder.class);
        if (order == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(order.getLocationId());
        refuseDeskSale(order);
        boolean confirmDispatched = command != null && command.confirmDispatched();
        switch (order.getStatus()) {
            case AWAITING_PAYMENT -> throw neverPaid();
            case EXPIRED -> {
                // A late payment is EXPIRED with its automatic refund on it (FR-013); a plain expired order was never
                // paid. Only the first can be refunded, and its stock was never taken, so nothing goes back.
                if (order.getRefund() == null) {
                    throw neverPaid();
                }
                return Optional.of(toDto(settleRefund(order)));
            }
            case REFUNDED -> {
                return Optional.of(toDto(settleRefund(order)));
            }
            case DISPATCHED -> {
                if (!confirmDispatched) {
                    throw ApiProblems.conflict(
                            ProblemTypes.DISPATCHED_NEEDS_CONFIRMATION,
                            "This order was already dispatched. Confirm that the goods have left to refund it anyway;"
                                    + " its stock will not come back.");
                }
            }
            case CONFIRMED -> {
                // Refunded before it was sent: the goods are still here.
            }
            default -> throw new IllegalStateException("Unknown status " + order.getStatus());
        }

        Instant now = auditInfoProvider.currentInstant();
        MerchOrder before = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(id).and("status").is(order.getStatus())),
                new Update()
                        .set("status", OrderStatus.REFUNDED)
                        .set(
                                "refund",
                                OrderRefund.builder()
                                        .amountCents(order.getTotalCents())
                                        .attempts(0)
                                        .status(OrderRefundStatus.PENDING)
                                        .requestedAt(now)
                                        .requestedBy(auditInfoProvider.currentUser())
                                        .build()),
                FindAndModifyOptions.options().returnNew(false),
                MerchOrder.class);
        if (before == null) {
            throw new OptimisticLockingFailureException(
                    "The order was changed by another save while you were refunding it. Reload it and retry.");
        }
        if (before.getStatus() == OrderStatus.CONFIRMED) {
            // Exactly once: only the update that left CONFIRMED gets here.
            ledger.restockAll(stockLines(before));
        }
        auditRecorder.record(AuditAction.Update, MerchOrder.ENTITY_NAME, id, 1);
        log.info("Order {} cancelled by the organiser; refunding {} cents", id, order.getTotalCents());
        return Optional.of(toDto(issueRefund(mongoTemplate.findById(id, MerchOrder.class))));
    }

    private static RuntimeException neverPaid() {
        return ApiProblems.conflict(
                ProblemTypes.ORDER_NOT_REFUNDABLE, "This order was never paid, so there is nothing to refund.");
    }

    /**
     * Asking again for an order whose refund already exists. A refund Stripe failed is retried (#6021), and one saved
     * but never sent, after a crash between the save and Stripe, is sent now under its first key. A refund Stripe has,
     * pending or completed, is left alone: asking again changes nothing.
     */
    private MerchOrder settleRefund(MerchOrder order) {
        OrderRefund refund = order.getRefund();
        boolean failed = refund.getStatus() == OrderRefundStatus.FAILED;
        boolean neverSent = refund.getStatus() == OrderRefundStatus.PENDING && refund.getRefundId() == null;
        return failed || neverSent ? issueRefund(order) : order;
    }

    /** Asks Stripe for the saved refund and records the answer. Never throws for a Stripe failure. */
    private MerchOrder issueRefund(MerchOrder order) {
        OrderRefund refund = order.getRefund();
        String id = order.getId();
        int asked = Math.max(1, refund.getAttempts());
        int attempt = refund.getStatus() == OrderRefundStatus.FAILED ? asked + 1 : asked;
        String key = "order-refund-" + id + "-" + attempt;
        String paymentIntentId =
                order.getPayment() == null ? null : order.getPayment().getPaymentIntentId();
        if (paymentIntentId == null) {
            recordFailure(order, attempt, "No Stripe payment is recorded for this order.");
            return mongoTemplate.findById(id, MerchOrder.class);
        }
        metrics.refundRequested();
        RefundResult result;
        try {
            result = paymentGateway.refund(new ShopRefundRequest(
                    id,
                    paymentIntentId,
                    refund.getAmountCents(),
                    key,
                    // The account that received the payment, whatever the payment mode is now (FR-014, FR-017).
                    paymentAccounts.refundRoute(order.getPayment().getStripeAccount(), order.getLocationId())));
        } catch (PaymentGatewayException failed) {
            recordFailure(order, attempt, failed.getMessage());
            return mongoTemplate.findById(id, MerchOrder.class);
        }
        Instant now = auditInfoProvider.currentInstant();
        Update update = new Update()
                // Stripe has the refund: a late payment's order leaves EXPIRED (data-model.md § State transitions).
                .set("status", OrderStatus.REFUNDED)
                .set("refund.attempts", attempt)
                .set("refund.refundId", result.refundId())
                .set("refund.status", result.succeeded() ? OrderRefundStatus.REFUNDED : OrderRefundStatus.PENDING)
                .unset("refund.failureReason");
        if (result.succeeded()) {
            update.set("refund.completedAt", now).set("refundedAt", now);
        }
        // Guarded on the refund as it was read: a refund webhook that recorded an answer meanwhile, success or failure,
        // is never overwritten, and the shopper is mailed at most once.
        Criteria asRead = Criteria.where("_id").is(id).and("refund.status").is(refund.getStatus());
        asRead = refund.getRefundId() == null
                ? asRead.and("refund.refundId").is(null)
                : asRead.and("refund.refundId").is(refund.getRefundId());
        MerchOrder recorded = mongoTemplate.findAndModify(
                Query.query(asRead), update, FindAndModifyOptions.options().returnNew(true), MerchOrder.class);
        if (recorded != null && result.succeeded()) {
            metrics.refundSucceeded();
            // The organiser's cancellation, or a late payment's refund retried by hand, which mailed nothing yet.
            mailSender.send(
                    recorded.getRefund().getRequestedBy() != null
                            ? OrderMails.cancelledRefunded(recorded, link(recorded))
                            : OrderMails.refundedSoldOut(recorded, link(recorded)));
        }
        return mongoTemplate.findById(id, MerchOrder.class);
    }

    private void recordFailure(MerchOrder order, int attempt, String reason) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id")
                        .is(order.getId())
                        .and("refund.status")
                        .in(UNSETTLED)),
                new Update()
                        .set("refund.attempts", attempt)
                        .set("refund.status", OrderRefundStatus.FAILED)
                        .set("refund.failureReason", reason),
                MerchOrder.class);
        metrics.refundFailed();
        log.error(
                "ALERT refund of order {} ({} cents) failed and must be resolved by hand: {}",
                order.getId(),
                order.getRefund().getAmountCents(),
                reason);
    }

    // ---- Settings -------------------------------------------------------------------------------------------------

    @Override
    public ShopSettingsDto getSettings() {
        ShopSettings settings = mongoTemplate.findById(ShopSettings.ID, ShopSettings.class);
        return settings == null
                ? new ShopSettingsDto(0, 0)
                : new ShopSettingsDto(settings.getDeliveryFeeCents(), version(settings));
    }

    @Override
    public ShopSettingsDto updateSettings(ShopSettingsCommand command) {
        ShopSettings current = mongoTemplate.findById(ShopSettings.ID, ShopSettings.class);
        long expected = current == null ? 0 : version(current);
        if (command.version() != expected) {
            throw staleSettings();
        }
        Instant now = auditInfoProvider.currentInstant();
        String user = auditInfoProvider.currentUser();
        ShopSettings saved;
        if (current == null) {
            try {
                saved = mongoTemplate.insert(ShopSettings.builder()
                        .id(ShopSettings.ID)
                        .deliveryFeeCents(command.deliveryFeeCents())
                        .version(1L)
                        .updatedOnUtc(now)
                        .updatedBy(user)
                        .build());
            } catch (DuplicateKeyException savedMeanwhile) {
                throw staleSettings();
            }
        } else {
            Criteria guard = Criteria.where("_id").is(ShopSettings.ID);
            guard = current.getVersion() == null
                    ? guard.and("version").exists(false)
                    : guard.and("version").is(current.getVersion());
            saved = mongoTemplate.findAndModify(
                    Query.query(guard),
                    new Update()
                            .set("deliveryFeeCents", command.deliveryFeeCents())
                            .set("version", expected + 1)
                            .set("updatedAt", now)
                            .set("updatedBy", user),
                    FindAndModifyOptions.options().returnNew(true),
                    ShopSettings.class);
            if (saved == null) {
                throw staleSettings();
            }
        }
        auditRecorder.record(AuditAction.Update, ShopSettings.ENTITY_NAME, ShopSettings.ID, 1);
        log.info("Delivery fee set to {} cents", command.deliveryFeeCents());
        return new ShopSettingsDto(saved.getDeliveryFeeCents(), version(saved));
    }

    private static long version(ShopSettings settings) {
        return settings.getVersion() == null ? 0 : settings.getVersion();
    }

    private static OptimisticLockingFailureException staleSettings() {
        return new OptimisticLockingFailureException(
                "The shop settings were changed by another save. Reload them and retry.");
    }

    // ---- Mapping --------------------------------------------------------------------------------------------------

    private static List<StockLine> stockLines(MerchOrder order) {
        return order.getLines().stream()
                .map(line -> new StockLine(line.getProductId(), line.getSizeId(), line.getQuantity()))
                .toList();
    }

    /** A desk sale's money is the gym ledger's (spec 010 slice S9): the shop does not refund it. */
    private static void refuseDeskSale(MerchOrder order) {
        if (order.getChannel() == OrderChannel.POS) {
            throw ApiProblems.conflict(
                    ProblemTypes.DESK_SALE,
                    "This was sold at the front desk. Refund it from the member's billing or the day's sales.");
        }
    }

    static AdminOrderDto toDto(MerchOrder order) {
        OrderPayment payment = order.getPayment();
        OrderRefund refund = order.getRefund();
        return new AdminOrderDto(
                order.getId(),
                order.getNumber(),
                order.getStatus(),
                order.getCreatedOnUtc(),
                payment == null ? null : payment.getPaidAt(),
                order.getLines().stream().map(OrderServiceImpl::lineDto).toList(),
                order.getItemsCents(),
                order.getDeliveryCents(),
                order.getTotalCents(),
                order.getCurrency(),
                order.getEmail(),
                OrderServiceImpl.toDto(order.getAddress()),
                payment == null ? null : payment.getStatus(),
                // Only while it still waits: a webhook that confirms it afterwards settles the question.
                order.getStatus() == OrderStatus.AWAITING_PAYMENT
                        && payment != null
                        && payment.getUnconfirmedAlertedAt() != null,
                refund == null
                        ? null
                        : new AdminOrderRefundDto(
                                refund.getStatus(),
                                refund.getAmountCents(),
                                refund.getAttempts(),
                                refund.getRequestedAt(),
                                refund.getCompletedAt(),
                                refund.getFailureReason()),
                order.getDispatch() == null
                        ? null
                        : new OrderDispatchDto(
                                order.getDispatch().getDispatchedAt(),
                                order.getDispatch().getTrackingReference()),
                order.getReleasedAt(),
                payment == null ? null : payment.getStripeAccount(),
                payment == null ? 0 : payment.getApplicationFeeCents(),
                order.getChannel() == null ? OrderChannel.ONLINE : order.getChannel());
    }
}
