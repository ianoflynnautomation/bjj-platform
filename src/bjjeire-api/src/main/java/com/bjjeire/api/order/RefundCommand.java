package com.bjjeire.api.order;

/**
 * Cancels an order with a full refund (#6020).
 *
 * @param confirmDispatched the organiser confirms the goods already left; required to refund a dispatched order
 */
public record RefundCommand(boolean confirmDispatched) {}
