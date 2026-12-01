package com.bjjeire.api.account;

/**
 * What the shop needs to find an account holder's orders (data-model § "Linked orders").
 *
 * @param accountId the account the holder's signed-in orders belong to (#7007)
 * @param email the verified email, lower-cased and trimmed, that guest orders link by; null when the sign-in vouched
 *     for none, and then no guest order links (#7012, #7013)
 */
public record AccountOrderOwner(String accountId, String email) {}
