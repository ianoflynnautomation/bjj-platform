package com.bjjeire.api.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Sets the flat delivery fee (FR-017). It applies to orders made after the change; an order keeps the fee it was made
 * with. {@code version} is the one the change started from; a stale one is 409.
 */
public record ShopSettingsCommand(
        @NotNull @Min(0) @Max(5000) Integer deliveryFeeCents,
        @NotNull Long version) {}
