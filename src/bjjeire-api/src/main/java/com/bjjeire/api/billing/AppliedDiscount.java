package com.bjjeire.api.billing;

/**
 * A discount as it was taken on one invoice line: the name is copied, so the receipt still reads right after the owner
 * renames it.
 *
 * @param refId the membership the line is for
 * @param amount minor units taken off
 */
public record AppliedDiscount(String discountId, String name, String memberId, String refId, int amount) {}
