package com.bjjeire.api.pos;

/** The till's arithmetic, in minor units (#9253). Which sales and refunds count is the till day's concern. */
final class TillMaths {
    private TillMaths() {}

    /** @return the cash the drawer should hold: the float, plus cash taken, less cash given back */
    static int expectedCash(int openingFloat, int cashTotal, int cashRefunds) {
        return openingFloat + cashTotal - cashRefunds;
    }

    /** @return counted less expected; negative when the drawer is short */
    static int difference(int cashCounted, int expectedCash) {
        return cashCounted - expectedCash;
    }
}
