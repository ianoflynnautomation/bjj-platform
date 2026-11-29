package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import java.util.Optional;

/** Orders, by guests and account holders, and what Stripe reports about them (shop US3, accounts US2). */
public interface OrderService {

    /** The flat delivery fee and where BJJ Éire delivers (#6006). */
    ShopDeliveryDto getDelivery();

    /**
     * Holds the basket's stock and opens a Stripe Checkout (#6005, #6006, #6012).
     *
     * @param clientIp the caller's address, for the unpaid-orders limit (research R7)
     * @param account the signed-in account holder, or null for a guest. The order then belongs to the account from
     *     creation, with the account's verified email in place of the body's (#7006, #7007, FR-011)
     * @return the order's id and number and the Checkout page
     */
    OrderCheckoutDto create(CreateOrderCommand command, String clientIp, AccountIdentity account);

    /** The orders linked to the caller's account, newest first (#7008). Empty before the account's first save. */
    PagedResponse<AccountOrderSummaryDto> listForAccount(
            AccountIdentity caller, PaginationRequest paginationRequest, String basePath);

    /** One order linked to the caller's account; empty for any other order, as for an unknown id (#7009, #7010). */
    Optional<AccountOrderDto> getForAccount(String id, AccountIdentity caller);

    /** A linked order's open Checkout page again, while its hold lasts (#7008, #6008). */
    OrderCheckoutDto resumeForAccount(String id, AccountIdentity caller);

    /**
     * The order number and payment state for the page Stripe returns to (#7011, FR-014a).
     *
     * @return empty for an unknown session, or one whose order was made more than 24 hours ago
     */
    Optional<CheckoutStatusDto> checkoutStatus(String checkoutSessionId);

    /** A signed, paid Checkout Session: confirms the order, or refunds a late one with no stock left (#6007, #6009). */
    void onCheckoutPaid(String orderId, String checkoutSessionId, String paymentIntentId);

    /** A Checkout Session that closed unpaid: the order expires and its stock goes back (#6008). */
    void onCheckoutExpired(String orderId, String checkoutSessionId);

    /** Stripe's report on an order's refund: {@code succeeded}, {@code pending}, {@code failed} or {@code canceled}. */
    void onRefundUpdated(String orderId, String refundId, String status, String failureReason);

    /**
     * Ends unpaid holds whose Checkout has closed, for a missed expiry event (FR-011).
     *
     * @return how many orders expired
     */
    int expireLapsedHolds();
}
