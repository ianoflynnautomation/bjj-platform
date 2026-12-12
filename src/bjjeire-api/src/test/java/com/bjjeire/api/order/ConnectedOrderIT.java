package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.PaymentMode;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.testsupport.ConnectTestSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * An order is paid into the organisation's own account; stock falls and the order reaches the dashboard once the event
 * Stripe serves confirms it; a refund comes from the account that took it (spec 007 #9051, #9122, #9123).
 */
class ConnectedOrderIT extends OrderIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String SHOP_ACCOUNT = "acct_shop";

    @Test
    @Tag("#9051")
    void shouldPayTheOrderIntoTheOrganisationsAccountAndCountItOnceStripeConfirms() {
        ConnectTestSupport.connectCentral(mongoTemplate, SHOP_ACCOUNT);
        Product tee = productAt(HERE, "connected-tee");

        String orderId = placed(orderJson("aoife@example.test", 0, line(tee, SizeId.M, 2)))
                .at("/orderId")
                .asString();

        assertThat(shopPaymentGateway.checkouts()).hasSize(1);
        assertThat(shopPaymentGateway.checkouts().getFirst().route())
                .isEqualTo(new PaymentRoute(SHOP_ACCOUNT, 0, "bjjeire", HERE));
        assertThat(order(orderId).getPayment().getStripeAccount()).isEqualTo(SHOP_ACCOUNT);
        assertThat(order(orderId).getPayment().getApplicationFeeCents()).isZero();
        assertThat(stockOf(tee.getId(), SizeId.M)).isEqualTo(5);

        String eventId = "evt_connect_order";
        ResponseEntity<String> delivered = ConnectTestSupport.deliver(
                restTemplate, connectGateway, SHOP_ACCOUNT, eventId, paidEvent(eventId, order(orderId)), FIXED_NOW);

        assertThat(delivered.getStatusCode()).as(delivered.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(order(orderId).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(stockOf(tee.getId(), SizeId.M)).isEqualTo(3);
        assertThat(mongoTemplate.findById(eventId, OrderStripeEvent.class).isHandled())
                .isTrue();
        JsonNode listed = json(adminGet("")).at("/data/0");
        assertThat(listed.at("/id").asString()).isEqualTo(orderId);
        assertThat(listed.at("/stripeAccount").asString()).isEqualTo(SHOP_ACCOUNT);
        assertThat(listed.at("/applicationFeeCents").asInt()).isZero();
        assertThat(json(adminGet("/dashboard?period=TODAY")).at("/orders").asLong())
                .isEqualTo(1);
    }

    @Test
    @Tag("#9122")
    void shouldRefundTheOrderFromTheAccountThatTookIt() {
        ConnectTestSupport.connectCentral(mongoTemplate, SHOP_ACCOUNT);
        Product tee = productAt(HERE, "refund-tee");
        String orderId = placed(orderJson("aoife@example.test", 0, line(tee, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        String eventId = "evt_paid_" + orderId;
        ConnectTestSupport.deliver(
                restTemplate, connectGateway, SHOP_ACCOUNT, eventId, paidEvent(eventId, order(orderId)), FIXED_NOW);
        // Later the organisation pays per location; the order's money stays where it went.
        ConnectTestSupport.connectLocation(mongoTemplate, HERE, "acct_here");
        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);

        ResponseEntity<String> refunded = refund(orderId, false);

        assertThat(refunded.getStatusCode()).as(refunded.getBody()).isEqualTo(HttpStatus.OK);
        assertThat(shopPaymentGateway.refunds()).hasSize(1);
        assertThat(shopPaymentGateway.refunds().getFirst().route())
                .isEqualTo(new PaymentRoute(SHOP_ACCOUNT, 0, "bjjeire", HERE));
    }

    @Test
    @Tag("#9122")
    void shouldRefundAnOrderPaidBeforeConnectionFromThePlatformAccount() {
        Product tee = productAt(HERE, "legacy-tee");
        MerchOrder paid = confirmedOrder("aoife@example.test", tee, SizeId.M, 1);
        ConnectTestSupport.connectCentral(mongoTemplate, SHOP_ACCOUNT);

        refund(paid.getId(), false);

        assertThat(shopPaymentGateway.refunds().getFirst().route().stripeAccount())
                .isNull();
    }

    @Test
    @Tag("#9123")
    void shouldSellNothingAtALocationWithNoConnectedAccountInPerLocationMode() {
        ConnectTestSupport.connectCentral(mongoTemplate, SHOP_ACCOUNT);
        ConnectTestSupport.setMode(mongoTemplate, PaymentMode.PER_LOCATION);
        Product tee = productAt(HERE, "blocked-tee");

        ResponseEntity<String> refused = postOrder(orderJson("aoife@example.test", 0, line(tee, SizeId.M, 1)));

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(json(refused).at("/type").asString()).isEqualTo("urn:bjjeire:payment-account-missing");
        assertThat(orderCount()).isZero();
        assertThat(held(tee.getId(), SizeId.M)).isZero();
        assertThat(shopPaymentGateway.checkouts()).isEmpty();
    }

    private Product productAt(String locationId, String slug) {
        Product product = product(slug, 3000, stock(SizeId.M, 5));
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(product.getId())),
                new Update().set("locationId", locationId),
                Product.class);
        apiCache.removeByTag(com.bjjeire.api.common.ApiCache.MERCH_TAG);
        return mongoTemplate.findById(product.getId(), Product.class);
    }
}
