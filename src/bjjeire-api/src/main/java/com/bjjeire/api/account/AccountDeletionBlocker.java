package com.bjjeire.api.account;

/**
 * A feature's reason to keep an account for now (research R9). Each feature that holds something an account must not
 * lose while it is open contributes one; the {@code account} package asks them all before deleting.
 */
public interface AccountDeletionBlocker {
    /**
     * Tells whether this feature keeps the account from being deleted.
     *
     * @param accountId the account's id
     * @param deletedBy who would delete it: an open sign-up blocks every deletion (#7027), an undispatched paid order
     *     only the inactivity sweep's (#7034, FR-021)
     * @return true to keep the account
     */
    boolean blocks(String accountId, AccountDeletedBy deletedBy);
}
