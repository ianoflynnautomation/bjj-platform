package com.bjjeire.api.account;

import java.util.List;

/**
 * The shop's answer to "which orders belong to this account", for the organiser's account view (#7030). Published by
 * {@code account} and implemented by {@code order}, so this package never depends on the shop (ADR-0001).
 */
public interface AccountLinkedOrders {
    /**
     * Lists an account's linked orders: owned, and guest orders under its verified email (data-model § "Linked
     * orders"). Released orders are never linked.
     *
     * @param owner the account and its verified email
     * @return newest first
     */
    List<AdminAccountDto.AdminAccountOrderDto> linkedTo(AccountOrderOwner owner);
}
