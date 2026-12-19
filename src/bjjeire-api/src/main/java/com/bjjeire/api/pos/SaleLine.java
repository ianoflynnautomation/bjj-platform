package com.bjjeire.api.pos;

/**
 * One line of a sale, copied when sold so a later price change never alters it.
 *
 * @param kind {@link #DROP_IN}, {@link #CLASS_PACK}, {@link #MEMBERSHIP}, {@link #PRODUCT} or {@link #OTHER}
 * @param refId the plan, product or point-of-sale item
 * @param sizeId for a product, {@code XS} to {@code XXL}
 * @param amount {@code unitPrice × quantity}, minor units
 * @param taxRate basis points
 * @param membershipId for a plan, the id its membership is opened with
 */
public record SaleLine(
        String kind,
        String refId,
        String sizeId,
        String description,
        int quantity,
        int unitPrice,
        int amount,
        int taxRate,
        int taxAmount,
        String membershipId) {
    public static final String DROP_IN = "dropIn";
    public static final String CLASS_PACK = "classPack";
    public static final String MEMBERSHIP = "membership";
    public static final String PRODUCT = "product";
    public static final String OTHER = "other";

    /** @return whether the line opens a membership when the sale completes */
    public boolean plan() {
        return DROP_IN.equals(kind) || CLASS_PACK.equals(kind) || MEMBERSHIP.equals(kind);
    }
}
