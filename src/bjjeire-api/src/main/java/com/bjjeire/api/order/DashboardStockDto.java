package com.bjjeire.api.order;

import com.bjjeire.api.product.SizeId;

/**
 * What is left to sell of one product size now (#6024).
 *
 * @param available stock less what unpaid checkouts hold
 * @param low at or below the dashboard's {@code lowStockLevel}, sold out included
 * @param soldOut none left to sell
 */
public record DashboardStockDto(
        String productId, String name, SizeId sizeId, int available, boolean low, boolean soldOut) {}
