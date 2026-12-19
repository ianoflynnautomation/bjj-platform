package com.bjjeire.api.billing;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Invoice arithmetic, in minor units (ADR-0033). Discounts come off one after another, never below zero. Tax is worked
 * out on the discounted amount per line: inside it when prices include tax, added to it when they do not. Every
 * division rounds half up.
 */
public final class InvoiceMaths {
    private static final int BASIS = 10_000;

    private InvoiceMaths() {}

    /**
     * One thing to charge, before discounts.
     *
     * @param amount the list price in minor units
     * @param discounts in the order they are taken
     * @param taxRate basis points that replace the kind's rate, such as a point-of-sale item's own; null for the kind's
     */
    public record Charge(
            String kind,
            String refId,
            String memberId,
            String description,
            int amount,
            List<Discount> discounts,
            Integer taxRate) {
        public Charge {
            discounts = discounts == null ? List.of() : List.copyOf(discounts);
        }

        /** A charge taxed at its kind's rate. */
        public Charge(
                String kind, String refId, String memberId, String description, int amount, List<Discount> discounts) {
            this(kind, refId, memberId, description, amount, discounts, null);
        }
    }

    /**
     * @param pricesIncludeTax whether the price shown is the price paid
     * @param ratesBasisPoints rate per line kind; a missing kind is untaxed
     */
    public record TaxPolicy(boolean pricesIncludeTax, Map<String, Integer> ratesBasisPoints) {
        public TaxPolicy {
            ratesBasisPoints = ratesBasisPoints == null ? Map.of() : Map.copyOf(ratesBasisPoints);
        }

        /** @return the rate for {@code kind} in basis points; 0 when the location sets none */
        public int rateFor(String kind) {
            Integer rate = ratesBasisPoints.get(kind);
            return rate == null ? 0 : Math.max(0, rate);
        }
    }

    /** The priced invoice: its lines, the discounts as taken, the tax in it and what the payer pays. */
    public record Priced(List<InvoiceLine> lines, List<AppliedDiscount> discounts, int taxTotal, int total) {}

    /** @return the charges priced under {@code tax} */
    public static Priced price(List<Charge> charges, TaxPolicy tax) {
        List<InvoiceLine> lines = new ArrayList<>();
        List<AppliedDiscount> applied = new ArrayList<>();
        int taxTotal = 0;
        int total = 0;
        for (Charge charge : charges) {
            int remaining = Math.max(0, charge.amount());
            for (Discount discount : charge.discounts()) {
                int off = Math.min(remaining, discountOff(discount, remaining));
                if (off > 0) {
                    applied.add(new AppliedDiscount(
                            discount.getId(), discount.getName(), charge.memberId(), charge.refId(), off));
                }
                remaining -= off;
            }
            int rate = charge.taxRate() != null ? Math.max(0, charge.taxRate()) : tax.rateFor(charge.kind());
            int taxAmount = tax.pricesIncludeTax()
                    ? halfUp((long) remaining * rate, BASIS + (long) rate)
                    : halfUp((long) remaining * rate, BASIS);
            lines.add(new InvoiceLine(
                    charge.kind(),
                    charge.refId(),
                    charge.memberId(),
                    charge.description(),
                    remaining,
                    rate,
                    taxAmount));
            taxTotal += taxAmount;
            total += tax.pricesIncludeTax() ? remaining : remaining + taxAmount;
        }
        return new Priced(List.copyOf(lines), List.copyOf(applied), taxTotal, total);
    }

    /**
     * @param periodsUsed invoices the discount has already been taken on, for this membership
     * @return whether the discount still comes off the next period
     */
    public static boolean stillApplies(Discount discount, long periodsUsed) {
        if (!discount.isActive()) {
            return false;
        }
        return discount.getPeriods() == null || periodsUsed < discount.getPeriods();
    }

    private static int discountOff(Discount discount, int amount) {
        if (Discount.PERCENT.equals(discount.getKind())) {
            return halfUp((long) amount * Math.clamp(discount.getValue(), 0, BASIS), BASIS);
        }
        return Math.max(0, discount.getValue());
    }

    private static int halfUp(long numerator, long denominator) {
        if (numerator <= 0 || denominator <= 0) {
            return 0;
        }
        return (int) ((numerator * 2 + denominator) / (denominator * 2));
    }
}
