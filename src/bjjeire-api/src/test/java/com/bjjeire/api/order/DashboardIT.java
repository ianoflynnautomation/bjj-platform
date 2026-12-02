package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/** The organiser's sales and stock dashboard over real orders (User Story 6, FR-026, SC-005). */
class DashboardIT extends OrderIntegrationTest {
    private static final ZoneId IRELAND = ZoneId.of("Europe/Dublin");

    @Test
    @Tag("#6022")
    void shouldMatchTheOrdersListForEveryPeriod() {
        Product harp = product("harp", 4500, stock(SizeId.M, 10, SizeId.L, 10));
        Product shorts = product("shorts", 3000, stock(SizeId.M, 10));
        confirmedOrder("one@example.test", harp, SizeId.M, 2);
        confirmedOrder("two@example.test", shorts, SizeId.M, 1);
        MerchOrder cancelled = confirmedOrder("three@example.test", harp, SizeId.L, 1);
        assertThat(refund(cancelled.getId(), false).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(order(cancelled.getId()).getRefundedAt()).isNotNull();
        // Paid ten days ago: in the last 30 days but not the last 7.
        MerchOrder older = confirmedOrder("older@example.test", harp, SizeId.L, 3);
        movePaidAt(older, FIXED_NOW.minus(10, ChronoUnit.DAYS));
        // Paid last year, refunded today: refunded this year, taken last year.
        MerchOrder lastYear = confirmedOrder("last-year@example.test", shorts, SizeId.M, 2);
        assertThat(refund(lastYear.getId(), false).getStatusCode()).isEqualTo(HttpStatus.OK);
        movePaidAt(lastYear, Instant.parse("2025-12-20T12:00:00Z"));
        placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)));

        List<JsonNode> listed = everyListedOrder();
        List<String> failures = new ArrayList<>();
        for (String period : List.of("TODAY", "LAST_7_DAYS", "LAST_30_DAYS", "THIS_YEAR")) {
            JsonNode dashboard = json(adminGet("/dashboard?period=" + period));
            LocalDate from = LocalDate.parse(dashboard.at("/from").asString());
            LocalDate to = LocalDate.parse(dashboard.at("/to").asString());
            long orders = 0;
            long taken = 0;
            long refunded = 0;
            for (JsonNode row : listed) {
                if (within(row.at("/paidAt"), from, to)) {
                    orders++;
                    taken += row.at("/totalCents").asLong();
                }
                if (within(row.at("/refund/completedAt"), from, to)) {
                    refunded += row.at("/refund/amountCents").asLong();
                }
            }
            check(failures, period + " orders", dashboard.at("/orders").asLong(), orders);
            check(failures, period + " taken", dashboard.at("/takenCents").asLong(), taken);
            check(failures, period + " refunded", dashboard.at("/refundedCents").asLong(), refunded);
            check(failures, period + " net", dashboard.at("/netCents").asLong(), taken - refunded);
        }
        assertThat(failures).isEmpty();

        // Worked by hand for today (31 May): three orders paid today, and two refunds completed today.
        JsonNode today = json(adminGet("/dashboard?period=TODAY"));
        assertThat(today.at("/from").asString()).isEqualTo("2026-05-31");
        assertThat(today.at("/orders").asLong()).isEqualTo(3);
        assertThat(today.at("/takenCents").asLong()).isEqualTo(9000 + 3000 + 4500);
        assertThat(today.at("/refundedCents").asLong()).isEqualTo(4500 + 6000);
        assertThat(today.at("/netCents").asLong()).isEqualTo(16500 - 10500);
        JsonNode lastMonth = json(adminGet("/dashboard?period=LAST_30_DAYS"));
        assertThat(lastMonth.at("/orders").asLong()).isEqualTo(4);
    }

    @Test
    @Tag("#6023")
    void shouldListBestSellersWithUnitsAndMoneyPerSize() {
        Product harp = product("harp", 4500, stock(SizeId.M, 10, SizeId.L, 10));
        Product shorts = product("shorts", 3000, stock(SizeId.M, 10));
        confirmedOrder("one@example.test", harp, SizeId.M, 2);
        confirmedOrder("two@example.test", harp, SizeId.L, 1);
        confirmedOrder("three@example.test", shorts, SizeId.M, 1);

        JsonNode byProduct = json(adminGet("/dashboard?period=TODAY")).at("/byProduct");

        assertThat(byProduct.size()).isEqualTo(2);
        assertThat(byProduct.at("/0/productId").asString()).isEqualTo(harp.getId());
        assertThat(byProduct.at("/0/name").asString()).isEqualTo(harp.getName());
        assertThat(byProduct.at("/0/units").asInt()).isEqualTo(3);
        assertThat(byProduct.at("/0/cents").asLong()).isEqualTo(13500);
        assertThat(byProduct.at("/0/bySize/0/sizeId").asString()).isEqualTo("M");
        assertThat(byProduct.at("/0/bySize/0/units").asInt()).isEqualTo(2);
        assertThat(byProduct.at("/0/bySize/1/sizeId").asString()).isEqualTo("L");
        assertThat(byProduct.at("/1/productId").asString()).isEqualTo(shorts.getId());
    }

    @Test
    @Tag("#6024")
    void shouldMarkLowAndSoldOutSizesFromWhatIsLeftToSell() {
        Product harp = product("harp", 4500, stock(SizeId.M, 7, SizeId.XL, 1));
        confirmedOrder("one@example.test", harp, SizeId.M, 1);
        confirmedOrder("two@example.test", harp, SizeId.XL, 1);
        // An unpaid checkout holds one more M: it is not left to sell either.
        placed(orderJson("unpaid@example.test", 0, line(harp, SizeId.M, 1)));
        assertThat(held(harp.getId(), SizeId.M)).isEqualTo(1);

        JsonNode stock = json(adminGet("/dashboard?period=TODAY")).at("/stock");

        assertThat(stock.size()).isEqualTo(2);
        assertThat(stock.at("/0/productId").asString()).isEqualTo(harp.getId());
        assertThat(stock.at("/0/sizeId").asString()).isEqualTo("M");
        assertThat(stock.at("/0/available").asInt()).isEqualTo(5);
        assertThat(stock.at("/0/low").asBoolean()).isTrue();
        assertThat(stock.at("/0/soldOut").asBoolean()).isFalse();
        assertThat(stock.at("/1/sizeId").asString()).isEqualTo("XL");
        assertThat(stock.at("/1/available").asInt()).isZero();
        assertThat(stock.at("/1/soldOut").asBoolean()).isTrue();
    }

    @Test
    @Tag("#6022")
    void shouldRefuseACustomPeriodWithoutBothDatesOrBackwards() {
        for (String query : List.of(
                "?period=CUSTOM",
                "?period=CUSTOM&from=2026-05-01",
                "?period=CUSTOM&to=2026-05-01",
                "?period=CUSTOM&from=2026-05-02&to=2026-05-01",
                "?period=CUSTOM&from=yesterday&to=2026-05-01",
                "?period=FOREVER",
                "?period=CUSTOM&from=1999-12-31&to=2026-05-01")) {
            ResponseEntity<String> refused = adminGet("/dashboard" + query);
            assertThat(refused.getStatusCode()).as(query).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(refused.getBody()).as(query).contains("urn:bjjeire:");
        }
        // The largest date ISO allows reads as a date (an encoded +), and is refused by the window, not an overflow.
        // A built URI skips the template handler, which would encode the % a second time.
        HttpHeaders organiser = new HttpHeaders();
        organiser.setBearerAuth(ORGANISER_TOKEN);
        ResponseEntity<String> largest = restTemplate.exchange(
                URI.create(restTemplate.getUriTemplateHandler().expand(ADMIN + "/dashboard")
                        + "?period=CUSTOM&from=2026-01-01&to=%2B999999999-12-31"),
                HttpMethod.GET,
                new HttpEntity<>(organiser),
                String.class);
        assertThat(largest.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(largest.getBody()).contains("between 2000-01-01 and today");
        assertThat(json(adminGet("/dashboard")).at("/period").asString()).isEqualTo("TODAY");
        JsonNode custom = json(adminGet("/dashboard?period=CUSTOM&from=2026-05-01&to=2026-05-31"));
        assertThat(custom.at("/period").asString()).isEqualTo("CUSTOM");
        assertThat(custom.at("/from").asString()).isEqualTo("2026-05-01");
        assertThat(custom.at("/to").asString()).isEqualTo("2026-05-31");
    }

    @Test
    @Tag("#6025")
    void shouldRefuseTheDashboardToAnyoneWhoIsNotTheOrganiser() {
        record Caller(String token, HttpStatus expected) {}
        List<String> failures = new ArrayList<>();
        for (Caller caller : List.of(
                new Caller(null, HttpStatus.UNAUTHORIZED),
                new Caller(ACCOUNT_TOKEN, HttpStatus.FORBIDDEN),
                new Caller(ACCOUNT_TOKEN_WITHOUT_SCOPE, HttpStatus.FORBIDDEN),
                new Caller(READER_TOKEN, HttpStatus.FORBIDDEN))) {
            HttpStatus got = HttpStatus.valueOf(admin(HttpMethod.GET, "/dashboard?period=TODAY", null, caller.token())
                    .getStatusCode()
                    .value());
            if (got != caller.expected()) {
                failures.add(caller.token() + ": " + got);
            }
        }
        assertThat(failures).isEmpty();
    }

    // ---- Helpers ------------------------------------------------------------------------------------------------

    private void movePaidAt(MerchOrder order, Instant paidAt) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(order.getId())),
                Update.update("payment.paidAt", paidAt),
                MerchOrder.class);
    }

    /** Every order the admin list holds, read page by page as the organiser would. */
    private List<JsonNode> everyListedOrder() {
        List<JsonNode> rows = new ArrayList<>();
        int page = 1;
        JsonNode body;
        do {
            body = json(adminGet("?page=" + page + "&pageSize=100"));
            body.at("/data").forEach(rows::add);
            page++;
        } while (body.at("/pagination/hasNextPage").asBoolean());
        return rows;
    }

    private static boolean within(JsonNode instant, LocalDate from, LocalDate to) {
        if (instant.isMissingNode() || instant.isNull()) {
            return false;
        }
        LocalDate day = Instant.parse(instant.asString()).atZone(IRELAND).toLocalDate();
        return !day.isBefore(from) && !day.isAfter(to);
    }

    private static void check(List<String> failures, String what, long dashboard, long list) {
        if (dashboard != list) {
            failures.add(what + ": dashboard " + dashboard + ", list " + list);
        }
    }
}
