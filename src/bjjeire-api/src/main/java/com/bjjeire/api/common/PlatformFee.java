package com.bjjeire.api.common;

/** The platform fee (spec 007 FR-011a): one rule for every organisation, a rate in basis points set by the operator. */
public final class PlatformFee {
    /** 100% in basis points. */
    public static final int MAX_BASIS_POINTS = 10_000;

    private PlatformFee() {}

    /**
     * The fee on one payment, in whole cents. Half a cent rounds up; the fee never exceeds the payment.
     *
     * @param amountCents what the payer pays
     * @param basisPoints the rate, 0 to 10 000
     * @return 0 when either is 0 or less
     */
    public static int cents(int amountCents, int basisPoints) {
        if (amountCents <= 0 || basisPoints <= 0) {
            return 0;
        }
        long fee = ((long) amountCents * Math.min(basisPoints, MAX_BASIS_POINTS) + MAX_BASIS_POINTS / 2)
                / MAX_BASIS_POINTS;
        return (int) Math.min(fee, amountCents);
    }
}
