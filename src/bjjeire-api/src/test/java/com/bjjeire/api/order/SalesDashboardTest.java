package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.bjjeire.api.order.SalesDashboard.Range;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductOffer;
import com.bjjeire.api.product.SizeId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** The dashboard's figures from orders and products in memory (research R10). */
class SalesDashboardTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 5, 31);

    // ---- Periods: Irish calendar days -------------------------------------------------------------------------------

    @Test
    @Tag("#6022")
    void shouldCountEachPeriodInIrishCalendarDaysEndingToday() {
        assertThat(SalesDashboard.range(DashboardPeriod.TODAY, null, null, TODAY))
                .isEqualTo(new Range(TODAY, TODAY));
        assertThat(SalesDashboard.range(DashboardPeriod.LAST_7_DAYS, null, null, TODAY))
                .isEqualTo(new Range(LocalDate.of(2026, 5, 25), TODAY));
        assertThat(SalesDashboard.range(DashboardPeriod.LAST_30_DAYS, null, null, TODAY))
                .isEqualTo(new Range(LocalDate.of(2026, 5, 2), TODAY));
        assertThat(SalesDashboard.range(DashboardPeriod.THIS_YEAR, null, null, TODAY))
                .isEqualTo(new Range(LocalDate.of(2026, 1, 1), TODAY));
        assertThat(SalesDashboard.range(
                        DashboardPeriod.CUSTOM, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), TODAY))
                .isEqualTo(new Range(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)));
        // Dates given with another period are ignored: the period decides.
        assertThat(SalesDashboard.range(DashboardPeriod.TODAY, LocalDate.of(2020, 1, 1), null, TODAY))
                .isEqualTo(new Range(TODAY, TODAY));
    }

    @Test
    @Tag("#6022")
    void shouldRefuseACustomPeriodWithoutBothDatesOrBackwards() {
        LocalDate march = LocalDate.of(2026, 3, 1);
        for (LocalDate[] dates : new LocalDate[][] {
            {null, null},
            {march, null},
            {null, march},
            {march, march.minusDays(1)},
            // Outside the shop's lifetime: before 2000 or after today, up to the largest date ISO allows.
            {LocalDate.of(1999, 12, 31), march},
            {march, TODAY.plusDays(1)},
            {march, LocalDate.MAX}
        }) {
            assertThatThrownBy(() -> SalesDashboard.range(DashboardPeriod.CUSTOM, dates[0], dates[1], TODAY))
                    .as(Arrays.toString(dates))
                    .isInstanceOfSatisfying(
                            ResponseStatusException.class,
                            refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
    }

    @Test
    @Tag("#6022")
    void shouldStartAndEndEachDayAtIrishMidnightAcrossTheSummerTimeChange() {
        // Summer time starts at 01:00 UTC on 29 March 2026: Irish midnight is 00:00 UTC before it, 23:00 UTC after.
        Range week = SalesDashboard.range(DashboardPeriod.LAST_7_DAYS, null, null, LocalDate.of(2026, 3, 29));
        assertThat(week.start()).isEqualTo(Instant.parse("2026-03-23T00:00:00Z"));
        assertThat(week.end()).isEqualTo(Instant.parse("2026-03-29T23:00:00Z"));

        Product rash = new Product("p1", "Harp Rashguard");
        MerchOrder lastMinute = paid(rash, "2026-03-29T22:59:59Z", SizeId.M, 1, 4500);
        MerchOrder nextIrishDay = paid(rash, "2026-03-29T23:00:00Z", SizeId.M, 1, 4500);
        MerchOrder dayBefore = paid(rash, "2026-03-22T23:59:59Z", SizeId.M, 1, 4500);
        MerchOrder firstMoment = paid(rash, "2026-03-23T00:00:00Z", SizeId.M, 1, 4500);

        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.LAST_7_DAYS,
                week,
                List.of(lastMinute, nextIrishDay, dayBefore, firstMoment),
                List.of(),
                List.of());

        assertThat(dashboard.from()).isEqualTo(LocalDate.of(2026, 3, 23));
        assertThat(dashboard.to()).isEqualTo(LocalDate.of(2026, 3, 29));
        assertThat(dashboard.orders()).isEqualTo(2);
        assertThat(dashboard.takenCents()).isEqualTo(9000);
    }

    // ---- Totals (#6022) ---------------------------------------------------------------------------------------------

    @Test
    @Tag("#6022")
    void shouldTotalOrdersTakenRefundedAndNetForThePeriod() {
        Range today = new Range(TODAY, TODAY);
        Product rash = new Product("p1", "Harp Rashguard");
        MerchOrder first = withDelivery(paid(rash, "2026-05-31T09:00:00Z", SizeId.M, 2, 4500), 500);
        MerchOrder second = paid(rash, "2026-05-31T10:00:00Z", SizeId.L, 1, 4500);
        MerchOrder refundedToday = refunded(second, "2026-05-31T12:00:00Z");

        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.TODAY, today, List.of(first, refundedToday), List.of(refundedToday), List.of());

        assertThat(dashboard.period()).isEqualTo(DashboardPeriod.TODAY);
        assertThat(dashboard.orders()).isEqualTo(2);
        // Taken is what the shoppers paid, delivery included.
        assertThat(dashboard.takenCents()).isEqualTo(9500 + 4500);
        assertThat(dashboard.refundedCents()).isEqualTo(4500);
        assertThat(dashboard.netCents()).isEqualTo(9500);
        assertThat(dashboard.currency()).isEqualTo("EUR");
    }

    /** A period charged in dollars is labelled in dollars, not the euro constant (#9113). */
    @Test
    @Tag("#9113")
    void shouldTotalADollarPeriodInDollars() {
        Range today = new Range(TODAY, TODAY);
        Product rash = new Product("p1", "Harp Rashguard");
        MerchOrder sold = withDelivery(paid(rash, "2026-05-31T09:00:00Z", SizeId.M, 1, 4500), 650);
        sold.setCurrency("USD");

        DashboardDto dashboard =
                SalesDashboard.calculate(DashboardPeriod.TODAY, today, List.of(sold), List.of(), List.of());

        assertThat(dashboard.currency()).isEqualTo("USD");
        assertThat(dashboard.takenCents()).isEqualTo(5150);
        assertThat(dashboard.byCurrency()).singleElement().satisfies(row -> {
            assertThat(row.currency()).isEqualTo("USD");
            assertThat(row.takenCents()).isEqualTo(5150);
            assertThat(row.netCents()).isEqualTo(5150);
        });
    }

    /** Cents of two currencies are never one total (#9113). */
    @Test
    @Tag("#9113")
    void shouldNotAddCentsOfDifferentCurrenciesTogether() {
        Range today = new Range(TODAY, TODAY);
        Product euroTee = new Product("p1", "Euro Tee");
        Product dollarTee = new Product("p2", "Dollar Tee");
        MerchOrder euros = paid(euroTee, "2026-05-31T09:00:00Z", SizeId.M, 1, 4500);
        MerchOrder dollars = paid(dollarTee, "2026-05-31T10:00:00Z", SizeId.M, 1, 4500);
        dollars.setCurrency("USD");

        DashboardDto dashboard =
                SalesDashboard.calculate(DashboardPeriod.TODAY, today, List.of(euros, dollars), List.of(), List.of());

        assertThat(dashboard.takenCents()).isZero();
        assertThat(dashboard.byProduct()).isEmpty();
        assertThat(dashboard.byCurrency())
                .extracting(DashboardCurrencyDto::currency, DashboardCurrencyDto::takenCents)
                .containsExactly(tuple("EUR", 4500L), tuple("USD", 4500L));
    }

    @Test
    @Tag("#6022")
    void shouldCountARefundInThePeriodOfAnOrderPaidBeforeItAsRefundedNotTaken() {
        Range today = new Range(TODAY, TODAY);
        Product rash = new Product("p1", "Harp Rashguard");
        MerchOrder paidLastWeek =
                refunded(paid(rash, "2026-05-24T09:00:00Z", SizeId.M, 1, 4500), "2026-05-31T08:00:00Z");

        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.TODAY, today, List.of(paidLastWeek), List.of(paidLastWeek), List.of());

        assertThat(dashboard.orders()).isZero();
        assertThat(dashboard.takenCents()).isZero();
        assertThat(dashboard.refundedCents()).isEqualTo(4500);
        assertThat(dashboard.netCents()).isEqualTo(-4500);
        assertThat(dashboard.byProduct()).isEmpty();
    }

    @Test
    @Tag("#6022")
    void shouldShowZerosForAPeriodWithNoOrders() {
        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.TODAY, new Range(TODAY, TODAY), List.of(), List.of(), List.of());

        assertThat(dashboard.orders()).isZero();
        assertThat(dashboard.takenCents()).isZero();
        assertThat(dashboard.refundedCents()).isZero();
        assertThat(dashboard.netCents()).isZero();
        assertThat(dashboard.byProduct()).isEmpty();
        assertThat(dashboard.stock()).isEmpty();
    }

    // ---- Per product and size (#6023) -------------------------------------------------------------------------------

    @Test
    @Tag("#6023")
    void shouldSumUnitsAndMoneyPerProductAndSizeBestSellersFirst() {
        Range today = new Range(TODAY, TODAY);
        Product rash = new Product("p1", "Harp Rashguard");
        Product shorts = new Product("p2", "Harp Shorts");
        Product tee = new Product("p3", "Harp Tee");
        MerchOrder one = paid(rash, "2026-05-31T09:00:00Z", SizeId.M, 2, 4500);
        MerchOrder two = paid(rash, "2026-05-31T10:00:00Z", SizeId.L, 1, 4500);
        one.getLines().add(line(shorts, SizeId.M, 3, 3000));
        // The tee ties the shorts on units but took less money, so it comes after them.
        MerchOrder three = paid(tee, "2026-05-31T11:00:00Z", SizeId.S, 3, 2500);
        two.getLines().add(line(rash, SizeId.M, 1, 4000));

        DashboardDto dashboard =
                SalesDashboard.calculate(DashboardPeriod.TODAY, today, List.of(one, two, three), List.of(), List.of());

        assertThat(dashboard.byProduct())
                .extracting(DashboardProductDto::productId)
                .containsExactly("p1", "p2", "p3");
        DashboardProductDto best = dashboard.byProduct().getFirst();
        assertThat(best.name()).isEqualTo("Harp Rashguard");
        assertThat(best.kind()).isEqualTo(ProductKind.RASHGUARD);
        assertThat(best.units()).isEqualTo(4);
        // The price each line was sold at, not today's price.
        assertThat(best.cents()).isEqualTo(9000 + 4500 + 4000);
        assertThat(best.bySize())
                .containsExactly(new DashboardSizeDto(SizeId.M, 3, 13000), new DashboardSizeDto(SizeId.L, 1, 4500));
        assertThat(dashboard.byProduct().get(1).cents()).isEqualTo(9000);
        assertThat(dashboard.byProduct().get(2).cents()).isEqualTo(7500);
    }

    @Test
    @Tag("#6023")
    void shouldNameAProductAsItIsNowAndFallBackToTheNameItWasSoldUnder() {
        Range today = new Range(TODAY, TODAY);
        MerchOrder renamed = paid(new Product("p1", "Old Name"), "2026-05-31T09:00:00Z", SizeId.M, 1, 4500);
        MerchOrder deleted = paid(new Product("gone", "Gone Tee"), "2026-05-31T09:00:00Z", SizeId.M, 1, 2000);

        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.TODAY, today, List.of(renamed, deleted), List.of(), List.of(offer("p1", "New Name")));

        assertThat(dashboard.byProduct()).extracting(DashboardProductDto::name).containsExactly("New Name", "Gone Tee");
    }

    // ---- Stock (#6024) ----------------------------------------------------------------------------------------------

    @Test
    @Tag("#6024")
    void shouldListStockOfEverySizeMarkingLowAtFiveOrFewerAndSoldOutAtNone() {
        ProductOffer shorts = offer("p2", "Harp Shorts", SizeId.S, 6, SizeId.M, 5, SizeId.L, 1);
        ProductOffer rash = offer("p1", "Harp Rashguard", SizeId.M, 20, SizeId.XL, 0);

        DashboardDto dashboard = SalesDashboard.calculate(
                DashboardPeriod.TODAY, new Range(TODAY, TODAY), List.of(), List.of(), List.of(shorts, rash));

        assertThat(dashboard.lowStockLevel()).isEqualTo(5);
        // By product name, then size order.
        assertThat(dashboard.stock())
                .containsExactly(
                        new DashboardStockDto("p1", "Harp Rashguard", SizeId.M, 20, false, false),
                        new DashboardStockDto("p1", "Harp Rashguard", SizeId.XL, 0, true, true),
                        new DashboardStockDto("p2", "Harp Shorts", SizeId.S, 6, false, false),
                        new DashboardStockDto("p2", "Harp Shorts", SizeId.M, 5, true, false),
                        new DashboardStockDto("p2", "Harp Shorts", SizeId.L, 1, true, false));
    }

    // ---- Test data ----------------------------------------------------------------------------------------------

    private record Product(String id, String name) {}

    private static OrderLine line(Product product, SizeId sizeId, int quantity, int unitPriceCents) {
        return OrderLine.builder()
                .productId(product.id())
                .productName(product.name())
                .kind(product.name().contains("Rashguard") ? ProductKind.RASHGUARD : ProductKind.T_SHIRT)
                .sizeId(sizeId)
                .quantity(quantity)
                .unitPriceCents(unitPriceCents)
                .build();
    }

    private static MerchOrder paid(Product product, String paidAt, SizeId sizeId, int quantity, int unitPriceCents) {
        OrderLine line = line(product, sizeId, quantity, unitPriceCents);
        MerchOrder order = MerchOrder.builder()
                .id(product.id() + "-" + paidAt)
                .status(OrderStatus.CONFIRMED)
                .lines(new java.util.ArrayList<>(List.of(line)))
                .payment(OrderPayment.builder()
                        .status(OrderPaymentStatus.PAID)
                        .paidAt(Instant.parse(paidAt))
                        .build())
                .build();
        order.setItemsCents(line.lineCents());
        order.setTotalCents(line.lineCents());
        return order;
    }

    private static MerchOrder withDelivery(MerchOrder order, int deliveryCents) {
        order.setDeliveryCents(deliveryCents);
        order.setTotalCents(order.getItemsCents() + deliveryCents);
        return order;
    }

    private static MerchOrder refunded(MerchOrder order, String refundedAt) {
        order.setStatus(OrderStatus.REFUNDED);
        order.setRefundedAt(Instant.parse(refundedAt));
        order.setRefund(OrderRefund.builder()
                .status(OrderRefundStatus.REFUNDED)
                .amountCents(order.getTotalCents())
                .completedAt(Instant.parse(refundedAt))
                .build());
        return order;
    }

    private static ProductOffer offer(String id, String name, Object... sizeThenAvailable) {
        Map<SizeId, Integer> available = new EnumMap<>(SizeId.class);
        for (int i = 0; i < sizeThenAvailable.length; i += 2) {
            available.put((SizeId) sizeThenAvailable[i], (Integer) sizeThenAvailable[i + 1]);
        }
        return new ProductOffer(id, name, ProductKind.SHORTS, 3000, true, null, available, null, "EUR");
    }
}
