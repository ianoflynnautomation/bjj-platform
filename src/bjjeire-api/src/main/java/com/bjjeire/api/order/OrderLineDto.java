package com.bjjeire.api.order;

import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.SizeId;

/** One line of an order as it was bought (#6011). The prices are null for front desk (spec 007 FR-001b, #9107). */
public record OrderLineDto(
        String productId,
        String productName,
        ProductKind kind,
        SizeId sizeId,
        int quantity,
        Integer unitPriceCents,
        Integer lineCents,
        String photo) {}
