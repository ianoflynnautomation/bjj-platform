package com.bjjeire.api.order;

import com.bjjeire.api.product.SizeId;

/**
 * Units of one size sold in the period, and the money they took (#6023).
 *
 * @param cents the line prices the units were sold at, delivery excluded
 */
public record DashboardSizeDto(SizeId sizeId, int units, long cents) {}
