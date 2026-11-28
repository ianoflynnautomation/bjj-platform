package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.time.Instant;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/**
 * FR-022 and research R11: a paid order's records are kept six years for accounting, and an unpaid one 30 days, then
 * the TTL index removes them with the shopper's personal data.
 */
class OrderRetentionIT extends OrderIntegrationTest {
    // FIXED_NOW is 2026-05-31T00:00:00Z.

    @Test
    void shouldKeepAPaidOrderForSixYearsFromPayment() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));

        MerchOrder paid = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);

        assertThat(paid.getPayment().getPaidAt()).isEqualTo(FIXED_NOW);
        assertThat(paid.getRetainUntil()).isEqualTo(Instant.parse("2032-05-31T00:00:00Z"));
    }

    @Test
    void shouldKeepARefundedOrderForSixYearsFromPayment() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder paid = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);

        refund(paid.getId(), false);

        assertThat(order(paid.getId()).getRetainUntil()).isEqualTo(Instant.parse("2032-05-31T00:00:00Z"));
    }

    @Test
    void shouldKeepAnExpiredOrderFor30DaysFromExpiry() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        String id = placed(orderJson("late@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();

        postSignedWebhook(checkoutEvent("evt_exp", "checkout.session.expired", order(id), "unpaid", "order"));

        MerchOrder expired = order(id);
        assertThat(expired.getExpiredAt()).isEqualTo(FIXED_NOW);
        assertThat(expired.getRetainUntil()).isEqualTo(Instant.parse("2026-06-30T00:00:00Z"));
    }

    @Test
    void shouldRemoveOrdersThroughATtlIndexOnRetainUntil() {
        Document index =
                mongoTemplate
                        .getCollection(MerchOrder.ENTITY_NAME)
                        .listIndexes()
                        .into(new java.util.ArrayList<>())
                        .stream()
                        .filter(candidate -> "ttl_order_retainUntil".equals(candidate.getString("name")))
                        .findFirst()
                        .orElseThrow();

        assertThat(index.get("key", Document.class)).containsEntry("retainUntil", 1);
        assertThat(((Number) index.get("expireAfterSeconds")).longValue()).isZero();
    }
}
