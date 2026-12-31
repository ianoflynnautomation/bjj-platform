package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.order.ShopPaymentGateway.ShopRefundRequest;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** The organiser's orders: list and export, dispatch, refund and the delivery fee (User Story 5). */
class OrderAdminIT extends OrderIntegrationTest {

    @Test
    @Tag("#6018")
    void shouldListEveryOrderNewestFirstWithWhatTheOrganiserNeedsToFulfilIt() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5, SizeId.L, 5));
        MerchOrder older = confirmedOrder("older@example.test", harp, SizeId.M, 2);
        // Later createdAt for the second order, so the order of the list is not left to chance.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(older.getId())),
                Update.update("createdAt", FIXED_NOW.minusSeconds(60)),
                MerchOrder.class);
        MerchOrder newer = confirmedOrder("newer@example.test", harp, SizeId.L, 1);

        ResponseEntity<String> list = adminGet("?page=1&pageSize=20");

        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode data = json(list).at("/data");
        assertThat(data.size()).isEqualTo(2);
        assertThat(data.at("/0/id").asString()).isEqualTo(newer.getId());
        assertThat(data.at("/1/id").asString()).isEqualTo(older.getId());
        JsonNode row = data.at("/1");
        assertThat(row.at("/number").asString()).isEqualTo(older.getNumber());
        assertThat(row.at("/status").asString()).isEqualTo("CONFIRMED");
        assertThat(row.at("/createdAt").asString()).isNotBlank();
        assertThat(row.at("/paidAt").asString()).isNotBlank();
        assertThat(row.at("/lines/0/productName").asString()).isEqualTo(harp.getName());
        assertThat(row.at("/lines/0/sizeId").asString()).isEqualTo("M");
        assertThat(row.at("/lines/0/quantity").asInt()).isEqualTo(2);
        assertThat(row.at("/totalCents").asInt()).isEqualTo(9000);
        assertThat(row.at("/email").asString()).isEqualTo("older@example.test");
        assertThat(row.at("/address/name").asString()).isEqualTo("Aoife Byrne");
        assertThat(row.at("/address/postcode").asString()).isEqualTo("H91 E2K3");
        assertThat(row.at("/paymentStatus").asString()).isEqualTo("PAID");
        // Never the guest's key or its hash.
        assertThat(list.getBody()).doesNotContain("accessKey", "\"clientIp\"");
    }

    @Test
    @Tag("#6018")
    void shouldFilterTheListByStatusAndPageIt() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder confirmed = confirmedOrder("paid@example.test", harp, SizeId.M, 1);
        placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)));
        confirmedOrder("second@example.test", harp, SizeId.M, 1);

        JsonNode awaiting = json(adminGet("?status=AWAITING_PAYMENT"));
        JsonNode firstPage = json(adminGet("?status=CONFIRMED&page=1&pageSize=1"));

        assertThat(awaiting.at("/data").size()).isEqualTo(1);
        assertThat(awaiting.at("/data/0/email").asString()).isEqualTo("unpaid@example.test");
        assertThat(firstPage.at("/data").size()).isEqualTo(1);
        assertThat(firstPage.at("/pagination/totalItems").asInt()).isEqualTo(2);
        assertThat(firstPage.at("/pagination/hasNextPage").asBoolean()).isTrue();
        assertThat(json(adminGet("?status=CONFIRMED&page=2&pageSize=1"))
                        .at("/data/0/id")
                        .asString())
                .isIn(confirmed.getId(), firstPage.at("/data/0/id").asString())
                .isNotEqualTo(firstPage.at("/data/0/id").asString());
        assertThat(adminGet("?status=SHIPPED").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#6018")
    void shouldExportTheOrdersAsFormulaSafeCsvNamedByTheIrishDate() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        String id = placed(orderJson("=cmd@example.test", 0, line(harp, SizeId.M, 2))
                        .replace("\"Aoife Byrne\"", "\"=HYPERLINK(1)\""))
                .at("/orderId")
                .asString();
        pay(id);

        ResponseEntity<String> csv = adminGet("?format=csv");

        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csv.getHeaders().getContentType().isCompatibleWith(MediaType.parseMediaType("text/csv")))
                .isTrue();
        // FIXED_NOW is 2026-05-31T00:00:00Z, which is 31 May in Ireland.
        assertThat(csv.getHeaders().getContentDisposition().getFilename()).isEqualTo("order-2026-05-31.csv");
        List<String> rows = csv.getBody().lines().toList();
        assertThat(rows.get(0)).isEqualTo(String.join(",", OrderCsv.COLUMNS));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(1))
                .contains(order(id).getNumber(), "CONFIRMED", "9000", "'=HYPERLINK(1)", "'=cmd@example.test")
                .contains(harp.getName() + " M x2");
    }

    /** Merch sold at the gym's till is listed with the orders but has no email or address (spec 010 slice S9). */
    @Test
    @Tag("#6018")
    void shouldExportAFrontDeskSaleWithBlankDeliveryColumns() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder online = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        MerchOrder deskSale = confirmedOrder("desk@example.test", harp, SizeId.M, 1);
        deskSale.setChannel(OrderChannel.POS);
        deskSale.setStatus(OrderStatus.DISPATCHED);
        deskSale.setEmail(null);
        deskSale.setAddress(null);
        mongoTemplate.save(deskSale);

        ResponseEntity<String> csv = adminGet("?format=csv");

        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<String> rows = csv.getBody().lines().skip(1).toList();
        assertThat(rows).hasSize(2).anyMatch(row -> row.contains(online.getNumber()));
        assertThat(rows)
                .filteredOn(row -> row.contains(deskSale.getNumber()))
                .singleElement()
                .satisfies(row -> {
                    String[] cells = row.split(",", -1);
                    assertThat(cells).hasSize(OrderCsv.COLUMNS.size());
                    assertThat(cells[OrderCsv.COLUMNS.indexOf("totalCents")])
                            .isEqualTo(String.valueOf(deskSale.getTotalCents()));
                    for (String column : List.of(
                            "name", "email", "phone", "line1", "line2", "town", "county", "postcode", "country")) {
                        assertThat(cells[OrderCsv.COLUMNS.indexOf(column)])
                                .as(column)
                                .isEmpty();
                    }
                });
    }

    @Test
    @Tag("#6019")
    void shouldMarkAConfirmedOrderDispatchedWithItsTrackingAndMailTheShopper() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        int mailsBefore = mailer.sent().size();

        ResponseEntity<String> dispatched = dispatch(order.getId(), "{\"trackingReference\":\"AN123456789IE\"}");

        assertThat(dispatched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(dispatched).at("/status").asString()).isEqualTo("DISPATCHED");
        assertThat(json(dispatched).at("/dispatch/trackingReference").asString())
                .isEqualTo("AN123456789IE");
        MerchOrder stored = order(order.getId());
        assertThat(stored.getStatus()).isEqualTo(OrderStatus.DISPATCHED);
        assertThat(stored.getDispatch().getDispatchedAt()).isEqualTo(FIXED_NOW);
        assertThat(stored.getDispatch().getBy()).isEqualTo(AUTHENTICATED_USER);
        MailMessage mail = mailer.awaitSent(mailsBefore + 1).get(mailsBefore);
        assertThat(mail.to()).isEqualTo("aoife@example.test");
        assertThat(mail.subject()).contains("on its way", order.getNumber());
        assertThat(mail.body())
                .contains("AN123456789IE", harp.getName())
                .contains(SITE + "/account/orders/" + order.getId());

        // A second click changes nothing and sends nothing.
        assertThat(dispatch(order.getId(), "{}").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mailer.sent()).hasSize(mailsBefore + 1);
    }

    @Test
    @Tag("#6019")
    void shouldDispatchWithoutATrackingReference() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);

        ResponseEntity<String> dispatched = dispatch(order.getId(), null);

        assertThat(dispatched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(order(order.getId()).getDispatch().getTrackingReference()).isNull();
    }

    @Test
    @Tag("#6019")
    void shouldRefuseToDispatchAnOrderThatIsNotConfirmedOrATrackingReferenceOver100Characters() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        String unpaid = placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        MerchOrder paid = confirmedOrder("paid@example.test", harp, SizeId.M, 1);

        ResponseEntity<String> refused = dispatch(unpaid, "{}");
        ResponseEntity<String> tooLong = dispatch(paid.getId(), "{\"trackingReference\":\"" + "x".repeat(101) + "\"}");

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(refused.getBody()).contains("urn:bjjeire:order-not-confirmed");
        assertThat(order(unpaid).getStatus()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(tooLong.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tooLong.getBody()).contains("TrackingReference");
        assertThat(dispatch("0123456789abcdef01234567", "{}").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#6020")
    void shouldRefundAConfirmedOrderInFullReturnItsStockAndMailTheShopper() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        setDeliveryFee(650);
        String id = placed(orderJson("aoife@example.test", 650, line(harp, SizeId.M, 2)))
                .at("/orderId")
                .asString();
        MerchOrder order = pay(id);
        assertThat(stockOf(harp.getId(), SizeId.M)).isEqualTo(3);
        int mailsBefore = mailer.sent().size();

        ResponseEntity<String> refunded = refund(id, false);

        assertThat(refunded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(refunded).at("/status").asString()).isEqualTo("REFUNDED");
        assertThat(json(refunded).at("/refund/status").asString()).isEqualTo("REFUNDED");
        ShopRefundRequest asked = shopPaymentGateway.refunds().get(0);
        assertThat(asked.amountCents()).isEqualTo(9650);
        assertThat(asked.paymentIntentId()).isEqualTo("pi_test_" + id);
        assertThat(asked.idempotencyKey()).isEqualTo("order-refund-" + id + "-1");
        MerchOrder stored = order(id);
        assertThat(stored.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(stored.getRefund().getAmountCents()).isEqualTo(9650);
        assertThat(stored.getRefund().getRequestedBy()).isEqualTo(AUTHENTICATED_USER);
        assertThat(stored.getRefundedAt()).isEqualTo(FIXED_NOW);
        assertThat(stockOf(harp.getId(), SizeId.M)).isEqualTo(5);
        MailMessage mail = mailer.awaitSent(mailsBefore + 1).get(mailsBefore);
        assertThat(mail.to()).isEqualTo("aoife@example.test");
        assertThat(mail.subject()).contains("cancelled", order.getNumber());
        assertThat(mail.body()).contains("€96.50").contains(SITE + "/account/orders/" + id);
    }

    @Test
    @Tag("#6020")
    void shouldChangeNothingWhenAnOrderIsRefundedTwice() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        refund(order.getId(), false);
        int mailsAfterFirst = mailer.awaitSent(2).size();

        ResponseEntity<String> again = refund(order.getId(), false);

        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(shopPaymentGateway.refunds()).hasSize(1);
        assertThat(stockOf(harp.getId(), SizeId.M)).isEqualTo(5);
        assertThat(mailer.sent()).hasSize(mailsAfterFirst);
    }

    @Test
    @Tag("#6020")
    void shouldRefundADispatchedOrderOnlyWhenTheOrganiserConfirmsItLeftAndKeepItsStockOut() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        dispatch(order.getId(), "{}");

        ResponseEntity<String> refused = refund(order.getId(), false);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(refused.getBody()).contains("urn:bjjeire:dispatched-needs-confirmation");
        assertThat(order(order.getId()).getStatus()).isEqualTo(OrderStatus.DISPATCHED);
        assertThat(shopPaymentGateway.refunds()).isEmpty();

        ResponseEntity<String> refunded = refund(order.getId(), true);

        assertThat(refunded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(order(order.getId()).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        // The goods left: the stock does not come back.
        assertThat(stockOf(harp.getId(), SizeId.M)).isEqualTo(4);
    }

    @Test
    @Tag("#6020")
    void shouldRefuseToRefundAnOrderThatWasNeverPaid() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        String unpaid = placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        String expired = placed(orderJson("late@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        postSignedWebhook(checkoutEvent("evt_exp", "checkout.session.expired", order(expired), "unpaid", "order"));

        for (String id : new String[] {unpaid, expired}) {
            ResponseEntity<String> refused = refund(id, false);
            assertThat(refused.getStatusCode()).as(id).isEqualTo(HttpStatus.CONFLICT);
            assertThat(refused.getBody()).contains("urn:bjjeire:order-not-refundable");
        }
        assertThat(shopPaymentGateway.refunds()).isEmpty();
    }

    @Test
    @Tag("#6021")
    void shouldShowARefundStripeRefusedAsPendingAlertAndRetryItUnderANewKey() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        double failuresBefore = counter(OrderMetrics.REFUND_FAILED);
        shopPaymentGateway.failRefunds(1);

        ResponseEntity<String> failed = refund(order.getId(), false);

        assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(failed).at("/status").asString()).isEqualTo("REFUNDED");
        assertThat(json(failed).at("/refund/status").asString()).isEqualTo("FAILED");
        assertThat(json(failed).at("/refund/failureReason").asString()).contains("refused");
        assertThat(counter(OrderMetrics.REFUND_FAILED)).isEqualTo(failuresBefore + 1);
        // Not yet refunded: no cancellation mail.
        assertThat(mailer.sent()).hasSize(1);

        ResponseEntity<String> retried = refund(order.getId(), false);

        assertThat(json(retried).at("/refund/status").asString()).isEqualTo("REFUNDED");
        assertThat(shopPaymentGateway.refunds()).hasSize(1);
        assertThat(shopPaymentGateway.refunds().get(0).idempotencyKey())
                .isEqualTo("order-refund-" + order.getId() + "-2");
        assertThat(order(order.getId()).getRefund().getAttempts()).isEqualTo(2);
        // The stock came back once, with the first attempt.
        assertThat(stockOf(harp.getId(), SizeId.M)).isEqualTo(5);
        assertThat(mailer.awaitSent(2)).hasSize(2);
    }

    @Test
    void shouldShowAndChangeTheDeliveryFeeForNewOrdersOnlyGuardedByItsVersion() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder before = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);

        JsonNode initial = json(adminGet("/settings"));
        assertThat(initial.at("/deliveryFeeCents").asInt()).isZero();
        long version = initial.at("/version").asLong();

        ResponseEntity<String> saved = admin(
                HttpMethod.PUT, "/settings", "{\"deliveryFeeCents\":650,\"version\":" + version + "}", ORGANISER_TOKEN);

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(saved).at("/deliveryFeeCents").asInt()).isEqualTo(650);
        assertThat(json(saved).at("/version").asLong()).isEqualTo(version + 1);
        assertThat(orderService.getDelivery().deliveryFeeCents()).isEqualTo(650);
        assertThat(order(before.getId()).getDeliveryCents()).isZero();

        ResponseEntity<String> stale = admin(
                HttpMethod.PUT, "/settings", "{\"deliveryFeeCents\":700,\"version\":" + version + "}", ORGANISER_TOKEN);
        ResponseEntity<String> tooHigh = admin(
                HttpMethod.PUT,
                "/settings",
                "{\"deliveryFeeCents\":5001,\"version\":" + (version + 1) + "}",
                ORGANISER_TOKEN);

        assertThat(stale.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(stale.getBody()).contains("urn:bjjeire:conflict");
        assertThat(tooHigh.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tooHigh.getBody()).contains("DeliveryFeeCents");
        assertThat(orderService.getDelivery().deliveryFeeCents()).isEqualTo(650);
    }

    @Test
    void shouldRecordEachOrganiserWriteInTheAuditLog() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder dispatched = confirmedOrder("one@example.test", harp, SizeId.M, 1);
        MerchOrder refunded = confirmedOrder("two@example.test", harp, SizeId.M, 1);
        mongoTemplate.remove(new Query(), AuditLogEntry.class);

        dispatch(dispatched.getId(), "{}");
        refund(refunded.getId(), false);

        List<AuditLogEntry> entries = mongoTemplate.findAll(AuditLogEntry.class);
        assertThat(entries).extracting(AuditLogEntry::getEntityType).containsOnly(MerchOrder.ENTITY_NAME);
        assertThat(entries)
                .extracting(AuditLogEntry::getEntityId)
                .containsExactlyInAnyOrder(dispatched.getId(), refunded.getId());
        assertThat(entries).extracting(AuditLogEntry::getAction).containsOnly(AuditAction.Update);
        assertThat(entries).extracting(AuditLogEntry::getActor).containsOnly(AUTHENTICATED_USER);
    }

    /** #6025 lists the organiser's routes: nobody else may read or change an order. */
    @Test
    @Tag("#6025")
    void shouldRefuseEveryOrderAdminRouteToAnyoneWhoIsNotTheOrganiser() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);

        record Caller(String token, HttpStatus expected) {}
        record Call(HttpMethod method, String path, String body) {}
        List<String> failures = new ArrayList<>();
        for (Caller caller : List.of(
                new Caller(null, HttpStatus.UNAUTHORIZED),
                new Caller(ACCOUNT_TOKEN, HttpStatus.FORBIDDEN),
                new Caller(ACCOUNT_TOKEN_WITHOUT_SCOPE, HttpStatus.FORBIDDEN),
                new Caller(COACH_TOKEN, HttpStatus.FORBIDDEN))) {
            for (Call call : List.of(
                    new Call(HttpMethod.GET, "", null),
                    new Call(HttpMethod.GET, "?format=csv", null),
                    new Call(HttpMethod.POST, "/" + order.getId() + "/dispatch", "{}"),
                    new Call(HttpMethod.POST, "/" + order.getId() + "/refund", "{\"confirmDispatched\":true}"),
                    new Call(HttpMethod.GET, "/settings", null),
                    new Call(HttpMethod.PUT, "/settings", "{\"deliveryFeeCents\":0,\"version\":0}"))) {
                HttpStatus got = HttpStatus.valueOf(admin(call.method(), call.path(), call.body(), caller.token())
                        .getStatusCode()
                        .value());
                if (got != caller.expected()) {
                    failures.add(call.method() + " " + call.path() + " with " + caller.token() + ": " + got);
                }
            }
        }
        assertThat(failures).isEmpty();
        assertThat(order(order.getId()).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(shopPaymentGateway.refunds()).isEmpty();
    }

    @Test
    @Tag("#6018")
    void shouldMarkAnOrderPaidAtStripeWithNoConfirmingWebhook() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        String id = placed(orderJson("aoife@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id)),
                Update.update("payment.unconfirmedAlertedAt", Instant.parse("2026-05-31T00:10:00Z")),
                MerchOrder.class);

        assertThat(json(adminGet("")).at("/data/0/paymentUnconfirmed").asBoolean())
                .isTrue();
    }

    @Test
    @Tag("#6018")
    void shouldStopMarkingAPaymentUnconfirmedOnceTheOrderIsConfirmed() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        // The sweep raised it before a resent webhook confirmed it.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(order.getId())),
                Update.update("payment.unconfirmedAlertedAt", Instant.parse("2026-05-30T23:00:00Z")),
                MerchOrder.class);

        assertThat(json(adminGet("")).at("/data/0/paymentUnconfirmed").asBoolean())
                .isFalse();
    }

    /** A crash between saving the cancellation and asking Stripe must not leave the money with BJJ Éire for good. */
    @Test
    @Tag("#6020")
    void shouldAskStripeWhenAnOrganiserRefundWasSavedButNeverSent() {
        Product harp = product("harp", 4500, stock(SizeId.M, 5));
        MerchOrder order = confirmedOrder("aoife@example.test", harp, SizeId.M, 1);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(order.getId())),
                new Update()
                        .set("status", OrderStatus.REFUNDED)
                        .set(
                                "refund",
                                OrderRefund.builder()
                                        .amountCents(order.getTotalCents())
                                        .attempts(0)
                                        .status(OrderRefundStatus.PENDING)
                                        .requestedAt(FIXED_NOW)
                                        .requestedBy(AUTHENTICATED_USER)
                                        .build()),
                MerchOrder.class);

        ResponseEntity<String> completed = refund(order.getId(), false);

        assertThat(json(completed).at("/refund/status").asString()).isEqualTo("REFUNDED");
        assertThat(shopPaymentGateway.refunds())
                .singleElement()
                .satisfies(
                        asked -> assertThat(asked.idempotencyKey()).isEqualTo("order-refund-" + order.getId() + "-1"));
        assertThat(mailer.awaitSent(2).get(1).subject()).contains("cancelled");
    }

    /**
     * #6021: a late payment's automatic refund that Stripe refused, after Stripe stopped retrying the webhook, is
     * retried from the orders list.
     */
    @Test
    @Tag("#6021")
    void shouldRetryAFailedLatePaymentRefundAndCloseTheOrder() {
        Product harp = product("late", 4500, stock(SizeId.M, 1));
        String lateId = placed(orderJson("late@example.test", 0, line(harp, SizeId.M, 1)))
                .at("/orderId")
                .asString();
        postSignedWebhook(checkoutEvent("evt_exp", "checkout.session.expired", order(lateId), "unpaid", "order"));
        confirmedOrder("quick@example.test", harp, SizeId.M, 1);
        shopPaymentGateway.failRefunds(1);
        String latePayment = paidEvent("evt_late", order(lateId));
        assertThat(postSignedWebhook(latePayment).getStatusCode().is5xxServerError())
                .isTrue();
        assertThat(order(lateId).getStatus()).isEqualTo(OrderStatus.EXPIRED);
        assertThat(json(adminGet("?status=EXPIRED")).at("/data/0/refund/status").asString())
                .isEqualTo("FAILED");
        int mailsBefore = mailer.sent().size();

        ResponseEntity<String> retried = refund(lateId, false);

        assertThat(retried.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(retried).at("/status").asString()).isEqualTo("REFUNDED");
        assertThat(json(retried).at("/refund/status").asString()).isEqualTo("REFUNDED");
        assertThat(shopPaymentGateway.refunds())
                .singleElement()
                .satisfies(asked -> assertThat(asked.idempotencyKey()).isEqualTo("order-refund-" + lateId + "-2"));
        // The shopper hears the money is coming back; the sold-out wording, as for any late payment.
        MailMessage refundMail = mailer.awaitSent(mailsBefore + 1).get(mailsBefore);
        assertThat(refundMail.subject()).contains("refund issued");
        assertThat(refundMail.body()).contains(SITE + "/account/orders/" + lateId);
        // The stock was never theirs: nothing goes back on the shelf.
        assertThat(stockOf(harp.getId(), SizeId.M)).isZero();

        // Stripe's own retry of the late payment, arriving afterwards, changes nothing.
        assertThat(postSignedWebhook(latePayment).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(shopPaymentGateway.refunds()).hasSize(1);
        assertThat(order(lateId).getStatus()).isEqualTo(OrderStatus.REFUNDED);
    }
}
