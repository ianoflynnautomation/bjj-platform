package com.bjjeire.api.order;

/** The shop's settings. Send {@code version} back with the next change. */
public record ShopSettingsDto(int deliveryFeeCents, long version) {}
