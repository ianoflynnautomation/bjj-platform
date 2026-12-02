package com.bjjeire.api.order;

import com.bjjeire.api.product.ProductKind;
import java.util.List;

/**
 * One product's sales in the period (#6023).
 *
 * @param name the product's name now, or the name it was sold under when it no longer exists
 * @param cents the line prices its units were sold at, delivery excluded
 * @param bySize the sizes sold, in size order
 */
public record DashboardProductDto(
        String productId, String name, ProductKind kind, int units, long cents, List<DashboardSizeDto> bySize) {}
