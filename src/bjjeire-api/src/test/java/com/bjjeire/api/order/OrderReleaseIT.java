package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.AccountDeletedBy;
import com.bjjeire.api.account.AccountDeleting;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * Deleting an account releases its orders (accounts User Story 5, research R6): they are kept for accounting, belong to
 * no account, and never link to an account again, whatever its email. The organiser still fulfils them.
 */
class OrderReleaseIT extends OrderIntegrationTest {
    private static final String RORY = "rory";
    private static final String BEFORE = accountToken(RORY, FIXED_NOW.minusSeconds(60));
    private static final String AFTER = accountToken(RORY, FIXED_NOW.plusSeconds(1));

    @Autowired
    private ApplicationEventPublisher events;

    @Test
    @Tag("#7023")
    void shouldReleaseOwnedAndEmailMatchedOrdersAndLeaveEverythingElseAsItWas() {
        saveAccount(BEFORE);
        Product harp = product("released", 4500, stock(SizeId.M, 10));
        MerchOrder owned = pay(ownedOrder(harp, BEFORE));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 2);
        MerchOrder stranger = confirmedOrder("someone-else@example.test", harp, SizeId.M, 1);

        assertThat(deleteAccount(BEFORE).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        for (MerchOrder before : List.of(owned, guest)) {
            MerchOrder after = order(before.getId());
            assertThat(after.getReleasedAt()).as(before.getId()).isEqualTo(FIXED_NOW);
            assertThat(after.getAccountId()).isNull();
            assertThat(after.getStatus()).isEqualTo(before.getStatus());
            assertThat(after.getEmail()).isEqualTo(before.getEmail());
            assertThat(after.getTotalCents()).isEqualTo(before.getTotalCents());
            assertThat(after.getLines()).hasSameSizeAs(before.getLines());
            assertThat(after.getPayment().getPaidAt())
                    .isEqualTo(before.getPayment().getPaidAt());
            assertThat(after.getAddress().getLine1())
                    .isEqualTo(before.getAddress().getLine1());
            assertThat(after.getRetainUntil()).isEqualTo(before.getRetainUntil());
        }
        assertThat(order(stranger.getId()).getReleasedAt()).isNull();
    }

    /** FR-026: the release and the deletion are recorded with ids and counts only, never the deleted email or name. */
    @Test
    @Tag("#7023")
    void shouldAuditTheReleaseAndTheDeletionWithIdsAndCountsOnly() {
        saveAccount(BEFORE);
        String accountId = accountId(RORY);
        Product harp = product("audited", 4500, stock(SizeId.M, 10));
        MerchOrder owned = pay(ownedOrder(harp, BEFORE));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);

        deleteAccount(BEFORE);

        List<AuditLogEntry> entries = mongoTemplate.findAll(AuditLogEntry.class);
        assertThat(entries)
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountOrdersReleased)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getActor()).isEqualTo("SELF");
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                    assertThat(entry.getEntityIds()).containsExactlyInAnyOrder(owned.getId(), guest.getId());
                    assertThat(entry.getAffectedCount()).isEqualTo(2);
                });
        assertThat(entries)
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountDeleted)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getActor()).isEqualTo("SELF");
                    assertThat(entry.getEntityId()).isEqualTo(accountId);
                });
        assertThat(mongoTemplate.findAll(Document.class, "AuditLog"))
                .allSatisfy(entry -> assertThat(entry.toJson()).doesNotContain(accountEmail(RORY), "Aoife"));
    }

    @Test
    @Tag("#7023")
    void shouldLeaveAnAlreadyReleasedOrderAsItWasWhenReleasedAgain() {
        saveAccount(BEFORE);
        String accountId = accountId(RORY);
        Product harp = product("twice", 4500, stock(SizeId.M, 5));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);
        events.publishEvent(new AccountDeleting(accountId, AccountDeletedBy.SELF));
        Instant firstRelease = FIXED_NOW.minus(Duration.ofDays(1));
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(guest.getId())),
                Update.update("releasedAt", firstRelease),
                MerchOrder.class);

        events.publishEvent(new AccountDeleting(accountId, AccountDeletedBy.SELF));

        assertThat(order(guest.getId()).getReleasedAt()).isEqualTo(firstRelease);
        assertThat(mongoTemplate.findAll(AuditLogEntry.class))
                .filteredOn(entry -> entry.getAction() == AuditAction.AccountOrdersReleased)
                .hasSize(1);
    }

    @Test
    @Tag("#7024")
    void shouldNeverShowAReleasedOrderToANewAccountWithTheSameEmailButShowALaterGuestOrder() {
        saveAccount(BEFORE);
        Product harp = product("returning", 4500, stock(SizeId.M, 10));
        MerchOrder owned = pay(ownedOrder(harp, BEFORE));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);
        deleteAccount(BEFORE);

        saveAccount(AFTER);
        assertThat(json(accountOrders(AFTER)).at("/data").size()).isZero();
        assertThat(accountOrder(owned.getId(), AFTER).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(accountOrder(guest.getId(), AFTER).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        MerchOrder later = confirmedOrder(accountEmail(RORY).toUpperCase(java.util.Locale.ROOT), harp, SizeId.M, 1);

        JsonNode listed = json(accountOrders(AFTER)).at("/data");
        assertThat(listed.size()).isOne();
        assertThat(listed.get(0).at("/id").asString()).isEqualTo(later.getId());
    }

    @Test
    @Tag("#7025")
    void shouldLetTheOrganiserDispatchAReleasedOrderAndMailItsEmailWithNoAccountLink() {
        saveAccount(BEFORE);
        Product harp = product("dispatch-released", 4500, stock(SizeId.M, 5));
        MerchOrder owned = pay(ownedOrder(harp, BEFORE));
        deleteAccount(BEFORE);
        int mailsBefore = mailer.sent().size();

        ResponseEntity<String> dispatched = dispatch(owned.getId(), "{\"trackingReference\":\"AN123456789IE\"}");

        assertThat(dispatched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(dispatched).at("/releasedAt").asString()).isEqualTo(FIXED_NOW.toString());
        MailMessage mail = mailer.awaitSent(mailsBefore + 1).get(mailsBefore);
        assertThat(mail.to()).isEqualTo(accountEmail(RORY));
        assertThat(mail.body()).contains("AN123456789IE").doesNotContain("/account/orders", "Sign in");
    }

    @Test
    @Tag("#7025")
    void shouldLetTheOrganiserRefundAReleasedOrderAndMailItsEmailWithNoAccountLink() {
        saveAccount(BEFORE);
        Product harp = product("refund-released", 4500, stock(SizeId.M, 5));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);
        deleteAccount(BEFORE);
        int mailsBefore = mailer.sent().size();

        assertThat(refund(guest.getId(), false).getStatusCode()).isEqualTo(HttpStatus.OK);

        MailMessage mail = mailer.awaitSent(mailsBefore + 1).get(mailsBefore);
        assertThat(mail.to()).isEqualTo(accountEmail(RORY));
        assertThat(mail.subject()).contains("refunded");
        assertThat(mail.body()).doesNotContain("/account/orders", "Sign in");
    }

    /** The organiser's list marks a released order (spec assumption "The organiser's view"). */
    @Test
    @Tag("#7025")
    void shouldMarkAReleasedOrderInTheOrganisersList() {
        saveAccount(BEFORE);
        Product harp = product("marked", 4500, stock(SizeId.M, 5));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);
        MerchOrder stranger = confirmedOrder("someone-else@example.test", harp, SizeId.M, 1);
        deleteAccount(BEFORE);

        JsonNode list = json(adminGet("")).at("/data");
        assertThat(list.size()).isEqualTo(2);
        for (JsonNode row : list) {
            String expected = row.at("/id").asString().equals(guest.getId()) ? FIXED_NOW.toString() : null;
            if (expected == null) {
                assertThat(row.at("/releasedAt").isMissingNode()
                                || row.at("/releasedAt").isNull())
                        .as(stranger.getId())
                        .isTrue();
            } else {
                assertThat(row.at("/releasedAt").asString()).isEqualTo(expected);
            }
        }
    }

    /** Retention is unchanged (FR-027): the TTL index on retainUntil removes a released order like any other. */
    @Test
    @Tag("#7026")
    void shouldKeepAReleasedOrdersRetentionSoTheTtlIndexRemovesItAtRetainUntil() {
        saveAccount(BEFORE);
        Product harp = product("retained", 4500, stock(SizeId.M, 5));
        MerchOrder guest = confirmedOrder(accountEmail(RORY), harp, SizeId.M, 1);

        deleteAccount(BEFORE);

        assertThat(order(guest.getId()).getRetainUntil()).isEqualTo(Instant.parse("2032-05-31T00:00:00Z"));
        Document ttl =
                mongoTemplate
                        .getCollection(MerchOrder.ENTITY_NAME)
                        .listIndexes()
                        .into(new java.util.ArrayList<>())
                        .stream()
                        .filter(index -> "ttl_order_retainUntil".equals(index.getString("name")))
                        .findFirst()
                        .orElseThrow();
        // No filter that would spare a released order.
        assertThat(ttl).doesNotContainKey("partialFilterExpression");
        assertThat(((Number) ttl.get("expireAfterSeconds")).longValue()).isZero();
    }

    /** FR-021: an open merch order, paid and not yet dispatched, never blocks the holder's own deletion. */
    @Test
    @Tag("#7027")
    void shouldNotLetAnUndispatchedPaidOrderBlockTheHoldersOwnDeletion() {
        saveAccount(BEFORE);
        Product harp = product("open-order", 4500, stock(SizeId.M, 5));
        MerchOrder owned = pay(ownedOrder(harp, BEFORE));
        String awaiting = ownedOrder(harp, BEFORE);

        assertThat(deleteAccount(BEFORE).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(order(owned.getId()).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(owned.getId()).getReleasedAt()).isEqualTo(FIXED_NOW);
        assertThat(order(awaiting).getReleasedAt()).isEqualTo(FIXED_NOW);
    }

    private String ownedOrder(Product product, String token) {
        ResponseEntity<String> created =
                postOrder(orderJson("ignored@example.test", 0, line(product, SizeId.M, 1)), token);
        if (created.getStatusCode().value() != 201) {
            throw new IllegalStateException("Order refused: " + created.getBody());
        }
        return json(created).at("/orderId").asString();
    }

    private String accountId(String subject) {
        return mongoTemplate
                .findOne(Query.query(Criteria.where("subject").is(subject)), com.bjjeire.api.account.Account.class)
                .getId();
    }

    private ResponseEntity<String> deleteAccount(String token) {
        return restTemplate.exchange(
                ApiRoutes.ACCOUNT + "/me", HttpMethod.DELETE, jsonEntity(null, token), String.class);
    }
}
