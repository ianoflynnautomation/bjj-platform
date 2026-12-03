package com.bjjeire.api.account;

/**
 * Published, synchronously, when an account is about to be deleted and before anything is erased (research R6), so
 * {@code registration} anonymises its sign-ups and {@code order} releases its orders while the account, and its
 * verified email, can still be read. A listener that fails stops the deletion, which can then be retried; every
 * listener is idempotent. Carries ids only (ADR-0017).
 *
 * @param accountId the account's id, as sign-ups and orders refer to it
 * @param deletedBy who is deleting it, for the listeners' audit records
 */
public record AccountDeleting(String accountId, AccountDeletedBy deletedBy) {}
