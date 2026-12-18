package com.bjjeire.api.billing;

/**
 * One line of an invoice, in minor units. {@code amount} is after discounts; {@code taxAmount} is inside it when the
 * location's prices include tax, and added to the total when they do not.
 *
 * @param kind {@code membership}, {@code signUpFee}, {@code privateLesson}, {@code lateFee} or {@code sale}
 * @param refId the membership, booking or sale the line is for
 * @param taxRate basis points
 */
public record InvoiceLine(
        String kind, String refId, String memberId, String description, int amount, int taxRate, int taxAmount) {
    public static final String MEMBERSHIP = "membership";
    public static final String SIGN_UP_FEE = "signUpFee";
    public static final String PRIVATE_LESSON = "privateLesson";
    public static final String LATE_FEE = "lateFee";
    public static final String SALE = "sale";
}
