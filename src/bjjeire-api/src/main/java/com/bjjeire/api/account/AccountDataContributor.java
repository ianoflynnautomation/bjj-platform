package com.bjjeire.api.account;

/**
 * A feature's part of the account holder's data export (#7028, research R7). Published by {@code account} and
 * implemented by each feature that holds data about the holder, so each keeps owning its own data and this package
 * never depends on them (ADR-0001). A contributor adds only the holder's own data (#7029).
 */
public interface AccountDataContributor {
    /**
     * Adds this feature's data about the account to the export.
     *
     * @param owner the account and its verified email
     * @param sections where to add it
     */
    void contribute(AccountOrderOwner owner, AccountDataSections sections);
}
