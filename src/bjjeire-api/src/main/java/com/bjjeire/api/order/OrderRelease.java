package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountDeleting;
import com.bjjeire.api.account.AccountOrderOwner;
import com.bjjeire.api.account.AccountService;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Releases a deleting account's orders (research R6, #7023): every order it placed, and every guest order under its
 * verified email, gets {@code releasedAt} and loses {@code accountId}. Status, payment, refund, lines, delivery and
 * {@code retainUntil} are untouched, so the organiser still fulfils the order and the TTL index still removes it
 * (#7025, #7026). A released order never links to an account again (#7024).
 *
 * <p>Runs inside the deletion, before the account is erased, so its email can still be read. Idempotent: an order
 * already released is left as it is.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class OrderRelease {
    private final MongoTemplate mongoTemplate;
    private final AccountService accountService;
    private final AuditRecorder auditRecorder;
    private final Clock clock;

    @EventListener
    void onAccountDeleting(AccountDeleting event) {
        String accountId = event.accountId();
        AccountOrderOwner owner = new AccountOrderOwner(
                accountId, accountService.findEmail(accountId).orElse(null));
        Query linked = Query.query(LinkedOrders.linkedTo(owner));
        linked.fields().include("_id");
        List<String> ids = mongoTemplate.find(linked, MerchOrder.class).stream()
                .map(MerchOrder::getId)
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        long released = mongoTemplate
                .updateMulti(
                        Query.query(
                                Criteria.where("_id").in(ids).and("releasedAt").is(null)),
                        new Update().set("releasedAt", clock.instant()).unset("accountId"),
                        MerchOrder.class)
                .getModifiedCount();
        auditRecorder.recordAs(
                event.deletedBy().name(),
                AuditAction.AccountOrdersReleased,
                MerchOrder.ENTITY_NAME,
                accountId,
                ids,
                released);
        log.info("{} order(s) released for a deleted account", released);
    }
}
