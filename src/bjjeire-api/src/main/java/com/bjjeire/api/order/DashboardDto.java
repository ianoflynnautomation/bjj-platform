package com.bjjeire.api.order;

import java.time.LocalDate;
import java.util.List;

/**
 * The organiser's sales and stock dashboard (User Story 6). An order counts in the period it was paid in, and its
 * refund in the period the refund completed in, so the figures match the orders list read the same way (FR-026).
 *
 * @param from the period's first Irish day
 * @param to the period's last Irish day, included
 * @param orders orders paid in the period
 * @param takenCents what those orders took, delivery included
 * @param refundedCents refunds completed in the period, whenever their orders were paid
 * @param netCents taken less refunded; negative when refunds outweigh sales
 * @param lowStockLevel a size with this many or fewer left is low
 * @param byProduct units and money per product, best sellers first: by units, then money. Empty when the period took
 *     more than one currency; those products are on {@code byCurrency}
 * @param stock every size of every product, by product name then size
 * @param byCurrency one entry per currency taken or refunded. The fields above repeat the only entry when the period
 *     has one currency, and are zero when it has more than one
 */
public record DashboardDto(
        DashboardPeriod period,
        LocalDate from,
        LocalDate to,
        long orders,
        long takenCents,
        long refundedCents,
        long netCents,
        String currency,
        int lowStockLevel,
        List<DashboardProductDto> byProduct,
        List<DashboardStockDto> stock,
        List<DashboardCurrencyDto> byCurrency) {}
