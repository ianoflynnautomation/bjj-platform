package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.order.ShopPaymentGateway.CheckoutStatus;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.time.Duration;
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

/**
 * Orders placed while signed in belong to the account and are read only through it (accounts User Story 2, ADR-0019).
 * The order key of ADR-0018 is gone: a signed-out shopper sees only the order number and payment state.
 */
class AccountOrderIT extends OrderIntegrationTest {
    private static final String OTHER = "another-account-holder";

    @Test
    @Tag("#7007")
    void shouldMakeAnOrderPlacedSignedInBelongToTheAccountWithItsEmailWhetherOrNotItIsPaid() {
        saveAccount(ACCOUNT_TOKEN);
        Product harp = product("owned", 4500, stock(SizeId.M, 5));

        ResponseEntity<String> created =
                postOrder(orderJson("typed-by-someone@example.test", 0, line(harp, SizeId.M, 1)), ACCOUNT_TOKEN);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        MerchOrder stored = order(json(created).at("/orderId").asString());
        assertThat(stored.getStatus()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(stored.getAccountId()).isEqualTo(accountId(ACCOUNT_SUBJECT));
        // FR-011: the account's verified email, never the body's.
        assertThat(stored.getEmail()).isEqualTo(accountEmail(ACCOUNT_SUBJECT));
        assertThat(shopPaymentGateway.checkouts().getLast().customerEmail()).isEqualTo(accountEmail(ACCOUNT_SUBJECT));
    }

    @Test
    @Tag("#7011")
    void shouldTakeAGuestOrderWithNoTokenAndLinkItToNoAccount() {
        Product harp = product("guest", 4500, stock(SizeId.M, 5));

        ResponseEntity<String> created = postOrder(orderJson("guest@example.test", 0, line(harp, SizeId.M, 1)));

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        MerchOrder stored = order(json(created).at("/orderId").asString());
        assertThat(stored.getAccountId()).isNull();
        assertThat(stored.getEmail()).isEqualTo("guest@example.test");
        assertThat(created.getBody()).doesNotContain("orderKey").doesNotContain("accessKey");
    }

    /**
     * Research R10: a token that is present but no longer valid, here a deleted account's, is refused, never treated as
     * a guest; and the organiser's token is not an account's.
     */
    @Test
    @Tag("#7007")
    void shouldRefuseAnInvalidOrOrganiserTokenAndCreateNothing() {
        Product harp = product("refused", 4500, stock(SizeId.M, 5));
        String body = orderJson("a@example.test", 0, line(harp, SizeId.M, 1));
        String deleted = accountToken("deleted-holder", FIXED_NOW.minusSeconds(60));
        saveAccount(deleted);
        assertThat(restTemplate
                        .exchange(ApiRoutes.ACCOUNT + "/me", HttpMethod.DELETE, jsonEntity(null, deleted), String.class)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(postOrder(body, deleted).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(postOrder(body, "integration-test-token").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(orderCount()).isZero();
        assertThat(held(harp.getId(), SizeId.M)).isZero();
    }

    @Test
    @Tag("#7008")
    void shouldListTheAccountsOrdersNewestFirstAndOfferPaymentOnlyWhileTheHoldLasts() {
        saveAccount(ACCOUNT_TOKEN);
        Product harp = product("listed", 4500, stock(SizeId.M, 5));
        String older = json(postOrder(orderJson("a@example.test", 0, line(harp, SizeId.M, 2)), ACCOUNT_TOKEN))
                .at("/orderId")
                .asString();
        String newer = json(postOrder(orderJson("a@example.test", 0, line(harp, SizeId.M, 1)), ACCOUNT_TOKEN))
                .at("/orderId")
                .asString();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(older)),
                Update.update("createdAt", FIXED_NOW.minus(Duration.ofDays(1))),
                MerchOrder.class);
        pay(older);

        ResponseEntity<String> listed = accountOrders(ACCOUNT_TOKEN);

        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode data = json(listed).at("/data");
        assertThat(data.size()).isEqualTo(2);
        assertThat(data.get(0).at("/id").asString()).isEqualTo(newer);
        assertThat(data.get(0).at("/number").asString()).matches("^BJE-\\d{8}-[A-Z2-7]{6}$");
        assertThat(data.get(0).at("/status").asString()).isEqualTo("AWAITING_PAYMENT");
        assertThat(data.get(0).at("/totalCents").asInt()).isEqualTo(4500);
        assertThat(data.get(0).at("/itemCount").asInt()).isEqualTo(1);
        assertThat(data.get(0).at("/canResumePayment").asBoolean()).isTrue();
        assertThat(data.get(0).at("/createdAt").asString()).isEqualTo(FIXED_NOW.toString());
        assertThat(data.get(1).at("/id").asString()).isEqualTo(older);
        assertThat(data.get(1).at("/status").asString()).isEqualTo("CONFIRMED");
        assertThat(data.get(1).at("/itemCount").asInt()).isEqualTo(2);
        assertThat(data.get(1).at("/canResumePayment").asBoolean()).isFalse();
        assertThat(json(listed).at("/pagination/totalItems").asInt()).isEqualTo(2);
    }

    @Test
    @Tag("#7008")
    void shouldReturnTheSameStripePageWhileTheHoldLastsAndSayWhenItHasEnded() {
        saveAccount(ACCOUNT_TOKEN);
        Product harp = product("resume", 4500, stock(SizeId.M, 5));
        JsonNode checkout = json(postOrder(orderJson("a@example.test", 0, line(harp, SizeId.M, 1)), ACCOUNT_TOKEN));
        String id = checkout.at("/orderId").asString();

        ResponseEntity<String> resumed = resumeAccountCheckout(id, ACCOUNT_TOKEN);

        assertThat(resumed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(resumed).at("/checkoutUrl").asString())
                .isEqualTo(checkout.at("/checkoutUrl").asString());
        assertThat(shopPaymentGateway.checkouts()).hasSize(1);

        shopPaymentGateway.setCheckoutStatus(order(id).getPayment().getCheckoutSessionId(), CheckoutStatus.PAID);
        assertThat(json(resumeAccountCheckout(id, ACCOUNT_TOKEN)).at("/type").asString())
                .isEqualTo("urn:bjjeire:payment-received");
        shopPaymentGateway.setCheckoutStatus(order(id).getPayment().getCheckoutSessionId(), CheckoutStatus.OPEN);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                Update.update("holdExpiresAt", FIXED_NOW.minusSeconds(1)),
                MerchOrder.class);
        assertThat(json(resumeAccountCheckout(id, ACCOUNT_TOKEN)).at("/type").asString())
                .isEqualTo("urn:bjjeire:hold-expired");
    }

    @Test
    @Tag("#7009")
    void shouldShowALinkedOrdersItemsAmountsDeliveryStatusTrackingAndRefund() {
        saveAccount(ACCOUNT_TOKEN);
        setDeliveryFee(650);
        Product harp = product("details", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("a@example.test", 650, line(harp, SizeId.M, 2)), ACCOUNT_TOKEN))
                .at("/orderId")
                .asString();
        pay(id);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                new Update()
                        .set("status", OrderStatus.DISPATCHED)
                        .set("dispatch.dispatchedAt", FIXED_NOW)
                        .set("dispatch.trackingReference", "AN123456789IE"),
                MerchOrder.class);

        ResponseEntity<String> read = accountOrder(id, ACCOUNT_TOKEN);

        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode order = json(read);
        assertThat(order.at("/id").asString()).isEqualTo(id);
        assertThat(order.at("/status").asString()).isEqualTo("DISPATCHED");
        assertThat(order.at("/lines/0/productId").asString()).isEqualTo(harp.getId());
        assertThat(order.at("/lines/0/sizeId").asString()).isEqualTo("M");
        assertThat(order.at("/lines/0/quantity").asInt()).isEqualTo(2);
        assertThat(order.at("/itemsCents").asInt()).isEqualTo(9000);
        assertThat(order.at("/deliveryCents").asInt()).isEqualTo(650);
        assertThat(order.at("/totalCents").asInt()).isEqualTo(9650);
        assertThat(order.at("/address/name").asString()).isEqualTo("Aoife Byrne");
        assertThat(order.at("/address/postcode").asString()).isEqualTo("H91 E2K3");
        assertThat(order.at("/paidAt").asString()).isEqualTo(FIXED_NOW.toString());
        assertThat(order.at("/dispatch/trackingReference").asString()).isEqualTo("AN123456789IE");
        assertThat(order.at("/canResumePayment").asBoolean()).isFalse();
        assertThat(read.getBody()).doesNotContain("clientIp").doesNotContain("accountId");

        // The refund, once one was asked for: a pending one shows as such.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                new Update()
                        .set("status", OrderStatus.REFUNDED)
                        .set("refund.status", OrderRefundStatus.PENDING)
                        .set("refund.amountCents", 9650),
                MerchOrder.class);
        JsonNode refunded = json(accountOrder(id, ACCOUNT_TOKEN));
        assertThat(refunded.at("/status").asString()).isEqualTo("REFUNDED");
        assertThat(refunded.at("/refundStatus").asString()).isEqualTo("PENDING");
        assertThat(refunded.at("/totalCents").asInt()).isEqualTo(9650);
    }

    @Test
    @Tag("#7010")
    void shouldAnswerAnotherAccountsOrderAGuestOrderAndAnUnknownIdWithTheSameNotFound() {
        saveAccount(ACCOUNT_TOKEN);
        saveAccount(accountToken(OTHER));
        Product harp = product("guarded", 4500, stock(SizeId.M, 9));
        String theirs = json(postOrder(orderJson("x@example.test", 0, line(harp, SizeId.M, 1)), accountToken(OTHER)))
                .at("/orderId")
                .asString();
        String guest = json(postOrder(orderJson("someone-else@example.test", 0, line(harp, SizeId.M, 1))))
                .at("/orderId")
                .asString();

        List<ResponseEntity<String>> refused = List.of(
                accountOrder(theirs, ACCOUNT_TOKEN),
                accountOrder(guest, ACCOUNT_TOKEN),
                accountOrder("6650f0c2a1b2c3d4e5f60718", ACCOUNT_TOKEN),
                resumeAccountCheckout(theirs, ACCOUNT_TOKEN),
                resumeAccountCheckout(guest, ACCOUNT_TOKEN));

        assertThat(refused).allSatisfy(response -> {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(json(response).at("/type").asString()).isEqualTo("urn:bjjeire:not-found");
            assertThat(response.getBody())
                    .doesNotContain(order(theirs).getNumber())
                    .doesNotContain(order(guest).getNumber());
        });
        assertThat(json(accountOrders(ACCOUNT_TOKEN)).at("/data").size()).isZero();
        assertThat(accountOrders(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(accountOrder(theirs, "integration-test-token").getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Tag("#7011")
    void shouldTellTheReturnPageOnlyTheOrderNumberAndPaymentStateBySession() {
        Product harp = product("status", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("guest@example.test", 0, line(harp, SizeId.M, 1))))
                .at("/orderId")
                .asString();
        String session = order(id).getPayment().getCheckoutSessionId();

        JsonNode awaiting = json(checkoutStatus(session));
        assertThat(awaiting.at("/orderNumber").asString()).isEqualTo(order(id).getNumber());
        assertThat(awaiting.at("/paymentState").asString()).isEqualTo("AWAITING_PAYMENT");
        assertThat(awaiting.propertyNames()).containsExactlyInAnyOrder("orderNumber", "paymentState");

        pay(id);
        assertThat(json(checkoutStatus(session)).at("/paymentState").asString()).isEqualTo("CONFIRMED");
    }

    @Test
    @Tag("#7011")
    void shouldSayNotPaidForAnExpiredCheckoutAndNotFoundForAnUnknownOrOldSession() {
        Product harp = product("expired", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("guest@example.test", 0, line(harp, SizeId.M, 1))))
                .at("/orderId")
                .asString();
        String session = order(id).getPayment().getCheckoutSessionId();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                Update.update("status", OrderStatus.EXPIRED),
                MerchOrder.class);

        assertThat(json(checkoutStatus(session)).at("/paymentState").asString()).isEqualTo("NOT_PAID");
        assertThat(checkoutStatus("cs_test_unknown").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                Update.update("createdAt", FIXED_NOW.minus(Duration.ofHours(25))),
                MerchOrder.class);
        assertThat(checkoutStatus(session).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /** FR-014: no route reads an order with a key any more. */
    @Test
    @Tag("#7010")
    void shouldOfferNoGuestReadOrResumeOfAnOrder() {
        Product harp = product("gone", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("guest@example.test", 0, line(harp, SizeId.M, 1))))
                .at("/orderId")
                .asString();

        ResponseEntity<String> read =
                restTemplate.exchange(ApiRoutes.ORDER + "/" + id, HttpMethod.GET, jsonEntity(null, null), String.class);
        ResponseEntity<String> resumed = restTemplate.exchange(
                ApiRoutes.ORDER + "/" + id + "/checkout", HttpMethod.POST, jsonEntity(null, null), String.class);

        assertThat(read.getStatusCode().is2xxSuccessful()).isFalse();
        assertThat(resumed.getStatusCode().is2xxSuccessful()).isFalse();
        assertThat(read.getBody()).doesNotContain(order(id).getNumber());
        assertThat(resumed.getBody()).doesNotContain("checkout.stripe");
    }

    /** FR-014: the browser may no longer send an order key: CORS refuses a preflight that asks for one. */
    @Test
    @Tag("#7010")
    void shouldNoLongerAllowAnOrderKeyHeaderFromTheBrowser() {
        org.springframework.http.HttpHeaders preflight = new org.springframework.http.HttpHeaders();
        preflight.setOrigin("https://bjjeire.com");
        preflight.setAccessControlRequestMethod(HttpMethod.GET);
        preflight.setAccessControlRequestHeaders(List.of("X-Order-Key"));

        ResponseEntity<String> refused = restTemplate.exchange(
                ApiRoutes.ACCOUNT_ORDERS,
                HttpMethod.OPTIONS,
                new org.springframework.http.HttpEntity<>(preflight),
                String.class);

        assertThat(refused.getHeaders().getAccessControlAllowHeaders()).doesNotContain("X-Order-Key");
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** FR-015: the confirmation mail leads to the order in the account, never to a secret link. */
    @Test
    @Tag("#7018")
    void shouldLinkTheConfirmationMailToTheOrderInTheAccount() {
        Product harp = product("mailed", 4500, stock(SizeId.M, 5));
        String id = json(postOrder(orderJson("guest@example.test", 0, line(harp, SizeId.M, 1))))
                .at("/orderId")
                .asString();
        int before = mailer.sent().size();

        pay(id);

        MailMessage mail = mailer.awaitSent(before + 1).get(before);
        assertThat(mail.body())
                .contains("View your order")
                .contains(SITE + "/account/orders/" + id)
                .doesNotContain("#key=");
        // Stripe brings the shopper back to the return page, by its own session id (research R5).
        assertThat(shopPaymentGateway.checkouts().getLast().successUrl())
                .isEqualTo(SITE + "/shop/checkout/complete?session_id={CHECKOUT_SESSION_ID}");
    }

    private String accountId(String subject) {
        return mongoTemplate
                .findOne(Query.query(Criteria.where("subject").is(subject)), Account.class)
                .getId();
    }
}
