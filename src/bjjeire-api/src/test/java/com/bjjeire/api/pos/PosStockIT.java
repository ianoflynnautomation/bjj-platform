package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.order.MerchOrder;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** Merch sold at the desk takes the location's stock once and shows with the shop's orders ({@code #9251}). */
class PosStockIT extends PosIntegrationTest {
    @Autowired
    private org.springframework.transaction.support.TransactionOperations transactions;

    @Autowired
    private org.springframework.context.ApplicationEventPublisher events;

    @Test
    @Tag("#9251")
    void shouldTakeStockOnceAndListTheSaleWithTheShopsOrders() {
        posOn();
        String rashGuard = rashGuard(3000, 5);
        String readerId = reader();
        String saleId = sale(null, "[%s]".formatted(productLine(rashGuard, 2)))
                .path("id")
                .asString();
        String paymentId = body(card(saleId, readerId)).path("paymentId").asString();
        assertThat(stockOf(rashGuard)).isEqualTo(5);

        String eventId = readerPaid(paymentId);
        awaitSale(saleId, "completed");
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> stockOf(rashGuard) == 3);
        redeliver(eventId);

        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mongoTemplate.count(
                                org.springframework.data.mongodb.core.query.Query.query(
                                        org.springframework.data.mongodb.core.query.Criteria.where("saleId")
                                                .is(saleId)),
                                MerchOrder.class)
                        == 1);
        assertThat(stockOf(rashGuard)).isEqualTo(3);
        // The registry may run the listener again for the same sale (ADR-0017): it records and takes nothing more.
        transactions.executeWithoutResult(status -> events.publishEvent(new StockSold(saleId)));
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mongoTemplate
                                .getCollection("event_publication")
                                .countDocuments(new org.bson.Document(
                                        "listenerId", java.util.regex.Pattern.compile("PosOrderRecorder")))
                        == 0);
        assertThat(stockOf(rashGuard)).isEqualTo(3);
        assertThat(mongoTemplate.count(
                        org.springframework.data.mongodb.core.query.Query.query(
                                org.springframework.data.mongodb.core.query.Criteria.where("saleId")
                                        .is(saleId)),
                        MerchOrder.class))
                .isEqualTo(1);

        ResponseEntity<String> listed = get(ApiRoutes.ORDER + "/admin?page=1&pageSize=20", OWNER_TOKEN);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode order = body(listed).path("data").get(0);
        assertThat(order.path("channel").asString()).isEqualTo("POS");
        assertThat(order.path("status").asString()).isEqualTo("DISPATCHED");
        assertThat(order.path("totalCents").asInt()).isEqualTo(6000);
        assertThat(order.path("lines").get(0).path("quantity").asInt()).isEqualTo(2);

        ResponseEntity<String> refund = post(
                ApiRoutes.ORDER + "/admin/" + order.path("id").asString() + "/refund",
                "{\"confirmDispatched\":true}",
                OWNER_TOKEN);
        assertThat(refund.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(refund).path("type").asString()).isEqualTo("urn:bjjeire:desk-sale");
    }

    @Test
    @Tag("#9251")
    void shouldLeaveStockAloneForASaleThatIsCancelled() {
        posOn();
        String rashGuard = rashGuard(3000, 5);
        String saleId = sale(null, "[%s]".formatted(productLine(rashGuard, 1)))
                .path("id")
                .asString();
        // Held while the desk waits, so an online checkout cannot sell the same unit.
        assertThat(heldOf(rashGuard)).isEqualTo(1);

        assertThat(post(ADMIN + "/sale/" + saleId + "/cancel", "{}", FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(stockOf(rashGuard)).isEqualTo(5);
        assertThat(heldOf(rashGuard)).isZero();
        assertThat(mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), MerchOrder.class))
                .isZero();
    }
}
