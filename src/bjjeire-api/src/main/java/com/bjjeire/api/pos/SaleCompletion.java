package com.bjjeire.api.pos;

import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.membership.MembershipService;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * What follows a sale's payment (#9250–#9252). A sale moves out of {@code awaitingReader} once, so a redelivered event
 * changes nothing. A completed sale opens the memberships it paid for under the ids it chose when it started, so
 * opening them again opens nothing new, and its merch goes to the shop as {@link StockSold}, published once.
 */
@Slf4j
@Component
class SaleCompletion {
    private final MongoTemplate mongoTemplate;
    private final MembershipService memberships;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;

    SaleCompletion(
            MongoTemplate mongoTemplate,
            MembershipService memberships,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.memberships = memberships;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** A sale's payment succeeded: a card's event was read back by id, or the desk recorded cash. */
    void paid(String paymentId) {
        Sale sale = mongoTemplate.findAndModify(
                Query.query(
                        Criteria.where("paymentId").is(paymentId).and("state").is(Sale.AWAITING_READER)),
                new Update()
                        .set("state", Sale.COMPLETED)
                        .set("method", Payment.TERMINAL)
                        .set("completedAt", clock.instant())
                        .unset("failureCode")
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Sale.class);
        if (sale != null) {
            completed(sale);
            return;
        }
        // Cash completed in its request, or a redelivery: what the sale paid for is opened, once.
        Sale done = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("paymentId").is(paymentId).and("state").is(Sale.COMPLETED)),
                Sale.class);
        if (done != null) {
            completed(done);
        }
    }

    /** The reader declined or the payment failed: the sale is open again to retry, take cash or cancel. */
    void readerFailed(String paymentId) {
        Payment payment = mongoTemplate.findById(paymentId, Payment.class);
        mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("paymentId").is(paymentId).and("state").is(Sale.AWAITING_READER)),
                new Update()
                        .set("state", Sale.OPEN)
                        .set("failureCode", payment == null ? null : payment.getFailureCode())
                        .inc("version", 1),
                Sale.class);
    }

    /**
     * Opens what the sale paid for and hands its merch to the shop. Runs again on every delivery: opening a membership
     * is idempotent by its id, and the merch is handed to the shop once.
     */
    void completed(Sale sale) {
        for (SaleLine line : sale.getLines()) {
            if (line.plan() && line.membershipId() != null) {
                memberships.openSold(line.membershipId(), sale.getMemberId(), line.refId(), sale.getLocationId());
            }
        }
        boolean merch = sale.getLines().stream().anyMatch(line -> SaleLine.PRODUCT.equals(line.kind()));
        if (merch) {
            String saleId = sale.getId();
            // Marked and published in one transaction: exactly one StockSold is stored, and the registry retries it.
            transactions.executeWithoutResult(status -> {
                long marked = mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(saleId)
                                        .and("stockHandedAt")
                                        .exists(false)),
                                new Update().set("stockHandedAt", clock.instant()),
                                Sale.class)
                        .getModifiedCount();
                if (marked == 1) {
                    events.publishEvent(new StockSold(saleId));
                }
            });
        }
    }
}
