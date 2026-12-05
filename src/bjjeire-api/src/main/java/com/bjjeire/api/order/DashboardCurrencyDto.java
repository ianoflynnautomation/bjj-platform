package com.bjjeire.api.order;

import java.util.List;

/**
 * Sales and refunds in one currency. A period that took more than one currency has one of these per currency, so the
 * cents are never added together (#9113).
 *
 * @param orders orders paid in the period in this currency
 * @param takenCents what those orders took, delivery included
 * @param refundedCents refunds completed in the period in this currency
 * @param netCents taken less refunded
 * @param byProduct that currency's products, best sellers first
 */
public record DashboardCurrencyDto(
        String currency,
        long orders,
        long takenCents,
        long refundedCents,
        long netCents,
        List<DashboardProductDto> byProduct) {}
