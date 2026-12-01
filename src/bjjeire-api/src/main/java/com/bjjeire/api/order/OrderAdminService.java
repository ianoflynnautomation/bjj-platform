package com.bjjeire.api.order;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import java.util.Collection;
import java.util.Optional;

/** The organiser's side of merch orders: fulfilment, refunds and the shop's settings (User Story 5). */
public interface OrderAdminService {

    /**
     * Every order, newest first, optionally of one status (#6018) and of some refund statuses (#8003).
     *
     * @param refundStatuses empty for any refund or none
     */
    PagedResponse<AdminOrderDto> list(
            OrderStatus status,
            Collection<OrderRefundStatus> refundStatuses,
            PaginationRequest paginationRequest,
            String basePath);

    /** The same orders as CSV, every page, newest first (#6018). */
    String exportCsv(OrderStatus status, Collection<OrderRefundStatus> refundStatuses);

    /** The counts the admin overview shows, each a database count of what the matching list filter holds (#8003). */
    OrderAdminSummaryDto summary();

    /**
     * Marks a confirmed order sent and mails the shopper (#6019). Dispatching a dispatched order returns it unchanged.
     *
     * @return empty when no order has this id
     */
    Optional<AdminOrderDto> dispatch(String id, DispatchCommand command);

    /**
     * Cancels a paid order with a full refund (#6020). A refund Stripe could not complete is recorded {@code FAILED}
     * and alerted (#6021); asking again retries it under a new key. A completed or pending refund is returned
     * unchanged.
     *
     * @return empty when no order has this id
     */
    Optional<AdminOrderDto> refund(String id, RefundCommand command);

    ShopSettingsDto getSettings();

    /** Sets the delivery fee for orders made from now on (FR-017). */
    ShopSettingsDto updateSettings(ShopSettingsCommand command);
}
