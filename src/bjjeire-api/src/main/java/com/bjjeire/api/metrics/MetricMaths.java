package com.bjjeire.api.metrics;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The arithmetic behind the report and attendance figures (spec 010 slice S10, ADR-0034). Every rule here is fixed and
 * repeatable: the same records always give the same figure.
 */
public final class MetricMaths {
    /** A class at or above this fill, in percent, fills by default. */
    public static final int DEFAULT_FILLS = 80;
    /** A class under this fill, in percent, runs under by default. */
    public static final int DEFAULT_BELOW = 25;

    public static final String FILLS = "fills";
    public static final String UNDER = "under";
    public static final String BETWEEN = "between";

    private static final String QUANTITY_MARK = " × ";

    private MetricMaths() {}

    /**
     * Splits an amount in proportion to the weights, so the parts add up to it exactly. Each part is rounded down, and
     * what is left goes one unit at a time to the largest remainders, the earlier part first on a tie. With every
     * weight zero, the first part takes it all.
     *
     * @param amount the minor units to split
     * @param weights one per part; none gives no parts
     * @return the parts, in the weights' order
     */
    public static List<Integer> split(int amount, List<Integer> weights) {
        if (weights.isEmpty()) {
            return List.of();
        }
        long total = weights.stream().mapToLong(weight -> Math.max(0, weight)).sum();
        int[] parts = new int[weights.size()];
        if (total == 0) {
            parts[0] = amount;
            return IntStream.of(parts).boxed().toList();
        }
        long[] remainders = new long[parts.length];
        int given = 0;
        for (int i = 0; i < parts.length; i++) {
            long share = (long) amount * Math.max(0, weights.get(i));
            parts[i] = (int) (share / total);
            remainders[i] = share % total;
            given += parts[i];
        }
        List<Integer> order =
                new ArrayList<>(IntStream.range(0, parts.length).boxed().toList());
        order.sort(Comparator.comparingLong((Integer i) -> remainders[i])
                .reversed()
                .thenComparing(i -> i));
        for (int i = 0; i < amount - given; i++) {
            parts[order.get(i % parts.length)]++;
        }
        return IntStream.of(parts).boxed().toList();
    }

    /**
     * @param description a desk sale's line, such as {@code 2 × Rashguard}
     * @return the item it sold, without the quantity
     */
    public static String item(String description) {
        if (description == null || description.isBlank()) {
            return "sale";
        }
        int mark = description.indexOf(QUANTITY_MARK);
        return mark < 0 ? description : description.substring(mark + QUANTITY_MARK.length());
    }

    /** @return cancellations over memberships at the start, in basis points, rounded down; 0 with none at the start */
    public static long churnBasisPoints(long cancellations, long atStart) {
        return atStart == 0 ? 0 : cancellations * 10_000 / atStart;
    }

    /** @return the days from the first day to the last */
    public static long days(LocalDate first, LocalDate last) {
        return ChronoUnit.DAYS.between(first, last);
    }

    /** @return the average, rounded down; 0 for none */
    public static long averageDays(Collection<Long> days) {
        return days.isEmpty() ? 0 : days.stream().mapToLong(Long::longValue).sum() / days.size();
    }

    /** @return check-ins against places, in percent */
    public static double fillPercent(long checkIns, int places) {
        return checkIns * 100.0 / places;
    }

    /** @return the average of the fills as a whole percentage, rounded down */
    public static int averageFill(Collection<Double> fills) {
        if (fills.isEmpty()) {
            return 0;
        }
        double sum = fills.stream().mapToDouble(Double::doubleValue).sum();
        // A hair of slack so 85.0 stored as 84.9999… still reads 85.
        return (int) Math.floor(sum / fills.size() + 1e-9);
    }

    /** @return {@link #FILLS} at or above {@code fills}, {@link #UNDER} under {@code below}, else {@link #BETWEEN} */
    public static String status(int averageFill, int below, int fills) {
        if (averageFill >= fills) {
            return FILLS;
        }
        return averageFill < below ? UNDER : BETWEEN;
    }
}
