package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** The admin overview's shop counts, and the order list filtered to exactly what each counts (#8003, #8006). */
class OrderAdminSummaryIT extends OrderIntegrationTest {

    @Test
    @Tag("#8003")
    void shouldCountPaidOrdersNotYetDispatchedAndRefundsPendingOrFailed() {
        Product harp = product("harp", 4500, stock(SizeId.M, 20));
        confirmedOrder("waiting-1@example.test", harp, SizeId.M, 1);
        confirmedOrder("waiting-2@example.test", harp, SizeId.M, 1);
        dispatch(confirmedOrder("sent@example.test", harp, SizeId.M, 1).getId(), "{}");
        withRefund(confirmedOrder("pending@example.test", harp, SizeId.M, 1), OrderRefundStatus.PENDING);
        withRefund(confirmedOrder("failed@example.test", harp, SizeId.M, 1), OrderRefundStatus.FAILED);
        withRefund(confirmedOrder("done@example.test", harp, SizeId.M, 1), OrderRefundStatus.REFUNDED);
        placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)));

        ResponseEntity<String> summary = adminGet("/summary");

        assertThat(summary.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(summary).at("/awaitingDispatch").asLong()).isEqualTo(2);
        assertThat(json(summary).at("/unsettledRefunds").asLong()).isEqualTo(2);
    }

    @Test
    @Tag("#8003")
    void shouldCountZeroWhenNothingNeedsDoing() {
        JsonNode summary = json(adminGet("/summary"));

        assertThat(summary.at("/awaitingDispatch").isNumber()).isTrue();
        assertThat(summary.at("/awaitingDispatch").asLong()).isZero();
        assertThat(summary.at("/unsettledRefunds").asLong()).isZero();
    }

    @Test
    @Tag("#8003")
    void shouldFilterTheOrdersToExactlyTheRefundsTheOverviewCounts() {
        Product harp = product("harp", 4500, stock(SizeId.M, 20));
        MerchOrder pending =
                withRefund(confirmedOrder("pending@example.test", harp, SizeId.M, 1), OrderRefundStatus.PENDING);
        MerchOrder failed =
                withRefund(confirmedOrder("failed@example.test", harp, SizeId.M, 1), OrderRefundStatus.FAILED);
        withRefund(confirmedOrder("done@example.test", harp, SizeId.M, 1), OrderRefundStatus.REFUNDED);
        confirmedOrder("waiting@example.test", harp, SizeId.M, 1);

        JsonNode unsettled = json(adminGet("?refundStatus=PENDING&refundStatus=FAILED"));
        ResponseEntity<String> csv = adminGet("?format=csv&refundStatus=FAILED");

        List<String> ids = new ArrayList<>();
        unsettled.at("/data").forEach(row -> ids.add(row.at("/id").asString()));
        assertThat(ids).containsExactlyInAnyOrder(pending.getId(), failed.getId());
        assertThat(unsettled.at("/pagination/totalItems").asLong())
                .isEqualTo(json(adminGet("/summary")).at("/unsettledRefunds").asLong());
        assertThat(csv.getBody().lines().skip(1).toList())
                .singleElement()
                .satisfies(row -> assertThat(row).contains(failed.getNumber()));
        assertThat(adminGet("?refundStatus=LOST").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#8003")
    void shouldFilterTheOrdersToExactlyThePaidOrdersNotYetDispatched() {
        Product harp = product("harp", 4500, stock(SizeId.M, 20));
        MerchOrder waiting = confirmedOrder("waiting@example.test", harp, SizeId.M, 1);
        dispatch(confirmedOrder("sent@example.test", harp, SizeId.M, 1).getId(), "{}");

        JsonNode confirmed = json(adminGet("?status=CONFIRMED"));

        assertThat(confirmed.at("/data").size()).isEqualTo(1);
        assertThat(confirmed.at("/data/0/id").asString()).isEqualTo(waiting.getId());
        assertThat(confirmed.at("/pagination/totalItems").asLong())
                .isEqualTo(json(adminGet("/summary")).at("/awaitingDispatch").asLong());
    }

    @Test
    @Tag("#8006")
    void shouldRefuseTheShopSummaryToAnyoneWhoIsNotTheOrganiser() {
        record Caller(String token, HttpStatus expected) {}
        for (Caller caller : List.of(
                new Caller(null, HttpStatus.UNAUTHORIZED),
                new Caller(ACCOUNT_TOKEN, HttpStatus.FORBIDDEN),
                new Caller(ACCOUNT_TOKEN_WITHOUT_SCOPE, HttpStatus.FORBIDDEN),
                new Caller(READER_TOKEN, HttpStatus.FORBIDDEN))) {
            ResponseEntity<String> refused = admin(HttpMethod.GET, "/summary", null, caller.token());

            assertThat(refused.getStatusCode())
                    .as(String.valueOf(caller.token()))
                    .isEqualTo(caller.expected());
            assertThat(refused.getBody()).doesNotContain("awaitingDispatch");
        }
    }

    private MerchOrder withRefund(MerchOrder order, OrderRefundStatus status) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(order.getId())),
                new Update()
                        .set("status", OrderStatus.REFUNDED)
                        .set(
                                "refund",
                                OrderRefund.builder()
                                        .amountCents(order.getTotalCents())
                                        .attempts(1)
                                        .status(status)
                                        .requestedAt(FIXED_NOW)
                                        .requestedBy(AUTHENTICATED_USER)
                                        .build()),
                MerchOrder.class);
        return order(order.getId());
    }
}
