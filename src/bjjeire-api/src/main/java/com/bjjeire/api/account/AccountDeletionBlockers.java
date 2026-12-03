package com.bjjeire.api.account;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Every feature's {@link AccountDeletionBlocker}, asked together. Looked up when asked, not injected: the blockers read
 * the account through {@link AccountService}, which needs this class, so eager injection would be a cycle.
 */
@Component
@RequiredArgsConstructor
class AccountDeletionBlockers {
    private final ObjectProvider<AccountDeletionBlocker> blockers;

    /** Whether any feature keeps the account. */
    boolean blocked(String accountId, AccountDeletedBy deletedBy) {
        return blockers.orderedStream().anyMatch(blocker -> blocker.blocks(accountId, deletedBy));
    }
}
