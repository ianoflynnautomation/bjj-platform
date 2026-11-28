package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;

/** What Stripe's refund events do to an organiser's refund (contracts/stripe-webhook.md § Effects). */
class OrderRefundWebhookIT extends OrderIntegrationTest {

    /** An order the organiser refunded, which Stripe answered as pending. */
    private MerchOrder pendingRefund() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        shopPaymentGateway.answerRefundsPending(true);
        refund(order.getId(), false);
        MerchOrder pending = order(order.getId());
        assertThat(pending.getRefund().getStatus()).isEqualTo(OrderRefundStatus.PENDING);
        assertThat(pending.getRefundedAt()).isNull();
        return pending;
    }

    @Test
    @Tag("#6020")
    void shouldCompleteAPendingRefundWhenStripeReportsItSucceededAndMailTheShopperOnce() {
        MerchOrder order = pendingRefund();
        // Only the confirmation so far: the refund is not done yet.
        assertThat(mailer.sent()).hasSize(1);
        String refundId = order.getRefund().getRefundId();
        String payload = refundEvent("evt_refund_ok", "refund.updated", refundId, order.getId(), "succeeded");

        assertThat(postSignedWebhook(payload).getStatusCode()).isEqualTo(HttpStatus.OK);

        MerchOrder refunded = order(order.getId());
        assertThat(refunded.getRefund().getStatus()).isEqualTo(OrderRefundStatus.REFUNDED);
        assertThat(refunded.getRefund().getCompletedAt()).isEqualTo(FIXED_NOW);
        assertThat(refunded.getRefundedAt()).isEqualTo(FIXED_NOW);
        assertThat(mailer.awaitSent(2).get(1).subject()).contains("cancelled", order.getNumber());

        // The same event again, and a second report of the same refund, send nothing more.
        postSignedWebhook(payload);
        postSignedWebhook(refundEvent("evt_refund_again", "refund.created", refundId, order.getId(), "succeeded"));
        assertThat(mailer.sent()).hasSize(2);
    }

    @Test
    @Tag("#6021")
    void shouldShowARefundStripeFailedAsPendingCountItAndAlert() {
        MerchOrder order = pendingRefund();
        double failuresBefore = counter(OrderMetrics.REFUND_FAILED);

        postSignedWebhook(refundEvent(
                "evt_refund_failed", "refund.failed", order.getRefund().getRefundId(), order.getId(), "failed"));

        MerchOrder failed = order(order.getId());
        assertThat(failed.getRefund().getStatus()).isEqualTo(OrderRefundStatus.FAILED);
        assertThat(failed.getRefund().getFailureReason()).isEqualTo("expired_or_canceled_card");
        assertThat(failed.getRefundedAt()).isNull();
        assertThat(counter(OrderMetrics.REFUND_FAILED)).isEqualTo(failuresBefore + 1);
        assertThat(json(adminGet("")).at("/data/0/refund/status").asString()).isEqualTo("FAILED");
        assertThat(mailer.sent()).hasSize(1);
    }

    @Test
    @Tag("#6020")
    void shouldIgnoreAReportAboutAnotherRefundOfTheSameOrder() {
        MerchOrder order = pendingRefund();

        postSignedWebhook(refundEvent("evt_other", "refund.updated", "re_someone_else", order.getId(), "succeeded"));

        assertThat(order(order.getId()).getRefund().getStatus()).isEqualTo(OrderRefundStatus.PENDING);
        assertThat(order(order.getId()).getRefund().getRefundId())
                .isEqualTo(order.getRefund().getRefundId());
        assertThat(mailer.sent()).hasSize(1);
    }

    @Test
    @Tag("#6020")
    void shouldTakeTheFirstRefundStripeReportsWhenNoneWasRecorded() {
        MerchOrder order = pendingRefund();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(order.getId())),
                new Update().unset("refund.refundId"),
                MerchOrder.class);

        postSignedWebhook(refundEvent("evt_first", "refund.updated", "re_first", order.getId(), "succeeded"));
        postSignedWebhook(refundEvent("evt_second", "refund.updated", "re_second", order.getId(), "failed"));

        MerchOrder stored = order(order.getId());
        assertThat(stored.getRefund().getRefundId()).isEqualTo("re_first");
        assertThat(stored.getRefund().getStatus()).isEqualTo(OrderRefundStatus.REFUNDED);
    }
}
