package com.bjjeire.api.metrics;

import java.time.Instant;

/**
 * The share of one succeeded payment that one invoice line brought in (spec 010 slice S10). A payment's parts add up to
 * its amount exactly ({@link MetricMaths#split}). Revenue by plan, location, item and method adds these parts, and the
 * list behind each figure is these parts.
 *
 * @param paymentId the payment
 * @param memberId who paid, when known
 * @param locationId where it was taken
 * @param method how it was paid, or {@link #OTHER_METHOD} when the payment does not say
 * @param currency the payment's currency
 * @param at when it was taken
 * @param amount the share, in the currency's minor unit
 * @param planId the membership's plan, or {@link #NO_PLAN} for a line that is not a membership
 * @param planName the plan's name, or null
 * @param item the line's kind, or for a desk sale the item sold
 */
public record RevenuePart(
        String paymentId,
        String memberId,
        String locationId,
        String method,
        String currency,
        Instant at,
        long amount,
        String planId,
        String planName,
        String item) {
    public static final String NO_PLAN = "none";
    public static final String PLAN = "plan";
    public static final String LOCATION = "location";
    public static final String ITEM = "item";
    public static final String METHOD = "method";
    public static final String OTHER_METHOD = "other";

    public RevenuePart {
        // A payment may carry no method (a saved method with no type); grouping by method still needs a key.
        method = method == null ? OTHER_METHOD : method;
        planId = planId == null ? NO_PLAN : planId;
    }

    /**
     * @param dimension {@link #PLAN}, {@link #LOCATION}, {@link #ITEM} or {@link #METHOD}
     * @return this part's key under that dimension
     */
    public String key(String dimension) {
        return switch (dimension) {
            case PLAN -> planId;
            case LOCATION -> locationId;
            case ITEM -> item;
            case METHOD -> method;
            default -> throw new IllegalArgumentException("Unknown dimension " + dimension);
        };
    }

    /** @return whether {@code dimension} is one revenue is split by */
    public static boolean dimension(String dimension) {
        return PLAN.equals(dimension)
                || LOCATION.equals(dimension)
                || ITEM.equals(dimension)
                || METHOD.equals(dimension);
    }
}
