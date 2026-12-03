package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountDeletedBy;
import com.bjjeire.api.account.AccountDeletionBlocker;
import com.bjjeire.api.account.AccountOrderOwner;
import com.bjjeire.api.account.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * A paid order still to dispatch keeps an inactive account until it is sent or refunded (#7034, FR-031). It never
 * blocks the holder's own deletion or the organiser's (FR-021): the order is released and still fulfilled.
 */
@Component
@RequiredArgsConstructor
class OrderDeletionBlocker implements AccountDeletionBlocker {
    private final MongoTemplate mongoTemplate;
    private final AccountService accountService;

    @Override
    public boolean blocks(String accountId, AccountDeletedBy deletedBy) {
        if (deletedBy != AccountDeletedBy.INACTIVITY) {
            return false;
        }
        AccountOrderOwner owner = new AccountOrderOwner(
                accountId, accountService.findEmail(accountId).orElse(null));
        return mongoTemplate.exists(
                Query.query(new Criteria()
                        .andOperator(
                                LinkedOrders.linkedTo(owner),
                                Criteria.where("status").is(OrderStatus.CONFIRMED))),
                MerchOrder.class);
    }
}
