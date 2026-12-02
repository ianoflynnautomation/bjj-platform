package com.bjjeire.api.order;

import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductOffer;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.web.ApiProblems;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The dashboard's figures from orders and products already read (research R10). Needs no database, so the period rule
 * and the sums are tested on their own; {@link DashboardServiceImpl} feeds it.
 */
final class SalesDashboard {
    /** A size with this many or fewer left is low (FR-025). */
    static final int LOW_STOCK_LEVEL = 5;

    /**
     * The first day a custom period may start. Bounds the dates, so the largest one ISO allows is a 400 and never an
     * overflow when the day after it is worked out.
     */
    static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

    private SalesDashboard() {}

    /**
     * A run of whole Irish days.
     *
     * @param from the first day
     * @param to the last day, included
     */
    record Range(LocalDate from, LocalDate to) {
        /** Irish midnight at the start of {@code from}. */
        Instant start() {
            return from.atStartOfDay(OrderRules.IRELAND).toInstant();
        }

        /** Irish midnight at the end of {@code to}: the first moment not in the range. */
        Instant end() {
            return to.plusDays(1).atStartOfDay(OrderRules.IRELAND).toInstant();
        }

        boolean contains(Instant instant) {
            return instant != null && !instant.isBefore(start()) && instant.isBefore(end());
        }
    }

    /**
     * The days a period covers, ending today.
     *
     * @param from the first day of a custom period; ignored for the others
     * @param to the last day of a custom period; ignored for the others
     * @throws org.springframework.web.server.ResponseStatusException 400 for a custom period without both dates, with
     *     {@code from} after {@code to}, or outside {@link #EARLIEST} to today
     */
    static Range range(DashboardPeriod period, LocalDate from, LocalDate to, LocalDate today) {
        return switch (period) {
            case TODAY -> new Range(today, today);
            case LAST_7_DAYS -> new Range(today.minusDays(6), today);
            case LAST_30_DAYS -> new Range(today.minusDays(29), today);
            case THIS_YEAR -> new Range(today.withDayOfYear(1), today);
            case CUSTOM -> {
                if (from == null || to == null) {
                    throw ApiProblems.badRequest("A custom period needs both from and to dates.");
                }
                if (from.isAfter(to)) {
                    throw ApiProblems.badRequest("The from date must not be after the to date.");
                }
                if (from.isBefore(EARLIEST) || to.isAfter(today)) {
                    throw ApiProblems.badRequest("Dates must be between " + EARLIEST + " and today.");
                }
                yield new Range(from, to);
            }
        };
    }

    /**
     * Sums sales by when they were paid and refunds by when they completed, and lists the stock left.
     *
     * @param paid orders with a payment in the range; any others are skipped
     * @param refunded orders with a refund completed in the range; any others are skipped
     * @param products every product, for current names and stock
     */
    static DashboardDto calculate(
            DashboardPeriod period,
            Range range,
            Collection<MerchOrder> paid,
            Collection<MerchOrder> refunded,
            Collection<ProductOffer> products) {
        List<MerchOrder> sales = paid.stream()
                .filter(order -> order.getPayment() != null
                        && range.contains(order.getPayment().getPaidAt()))
                .toList();
        long taken = sales.stream().mapToLong(MerchOrder::getTotalCents).sum();
        long refunds = refunded.stream()
                .filter(order -> order.getRefund() != null && range.contains(order.getRefundedAt()))
                .mapToLong(order -> order.getRefund().getAmountCents())
                .sum();

        Map<String, String> currentNames = new LinkedHashMap<>();
        products.forEach(product -> currentNames.put(product.id(), product.name()));

        return new DashboardDto(
                period,
                range.from(),
                range.to(),
                sales.size(),
                taken,
                refunds,
                taken - refunds,
                MerchOrder.CURRENCY,
                LOW_STOCK_LEVEL,
                byProduct(sales, currentNames),
                stock(products));
    }

    private static List<DashboardProductDto> byProduct(List<MerchOrder> sales, Map<String, String> currentNames) {
        Map<String, ProductSales> totals = new LinkedHashMap<>();
        for (MerchOrder order : sales) {
            for (OrderLine line : order.getLines()) {
                totals.computeIfAbsent(line.getProductId(), id -> new ProductSales(line))
                        .add(line);
            }
        }
        return totals.values().stream()
                .map(sold -> sold.toDto(currentNames.getOrDefault(sold.productId, sold.soldAs)))
                .sorted(Comparator.comparingInt(DashboardProductDto::units)
                        .reversed()
                        .thenComparing(Comparator.comparingLong(DashboardProductDto::cents)
                                .reversed())
                        .thenComparing(DashboardProductDto::name))
                .toList();
    }

    private static List<DashboardStockDto> stock(Collection<ProductOffer> products) {
        List<DashboardStockDto> rows = new ArrayList<>();
        products.stream()
                .sorted(Comparator.comparing(ProductOffer::name).thenComparing(ProductOffer::id))
                .forEach(product -> new EnumMap<>(product.available())
                        .forEach((sizeId, available) -> rows.add(new DashboardStockDto(
                                product.id(),
                                product.name(),
                                sizeId,
                                available,
                                available <= LOW_STOCK_LEVEL,
                                available <= 0))));
        return rows;
    }

    /** One product's running totals while the lines are read. */
    private static final class ProductSales {
        private final String productId;
        private final String soldAs;
        private final ProductKind kind;
        private final Map<SizeId, long[]> bySize = new EnumMap<>(SizeId.class);

        ProductSales(OrderLine first) {
            this.productId = first.getProductId();
            this.soldAs = first.getProductName();
            this.kind = first.getKind();
        }

        void add(OrderLine line) {
            long[] unitsAndCents = bySize.computeIfAbsent(line.getSizeId(), size -> new long[2]);
            unitsAndCents[0] += line.getQuantity();
            unitsAndCents[1] += line.lineCents();
        }

        DashboardProductDto toDto(String name) {
            List<DashboardSizeDto> sizes = new ArrayList<>();
            bySize.forEach((sizeId, unitsAndCents) ->
                    sizes.add(new DashboardSizeDto(sizeId, (int) unitsAndCents[0], unitsAndCents[1])));
            return new DashboardProductDto(
                    productId,
                    name,
                    kind,
                    sizes.stream().mapToInt(DashboardSizeDto::units).sum(),
                    sizes.stream().mapToLong(DashboardSizeDto::cents).sum(),
                    sizes);
        }
    }
}
