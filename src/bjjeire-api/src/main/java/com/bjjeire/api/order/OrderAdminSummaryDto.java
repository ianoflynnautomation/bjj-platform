package com.bjjeire.api.order;

/**
 * What the shop has waiting for the organiser, for the admin overview (#8003). Each count is the total of the order
 * list filtered the same way.
 *
 * @param awaitingDispatch orders paid but not yet dispatched: {@code status=CONFIRMED}
 * @param unsettledRefunds refunds Stripe has not completed or could not complete:
 *     {@code refundStatus=PENDING&refundStatus=FAILED}
 */
public record OrderAdminSummaryDto(long awaitingDispatch, long unsettledRefunds) {}
