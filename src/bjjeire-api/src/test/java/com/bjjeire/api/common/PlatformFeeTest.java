package com.bjjeire.api.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The platform fee from basis points (spec 007 FR-011a, T098). */
class PlatformFeeTest {
    @ParameterizedTest(name = "{0} cents at {1} bp is {2} cents")
    @CsvSource({
        "2500, 0, 0",
        "2500, 100, 25",
        "2500, 250, 63", // 62.5 rounds up
        "2500, 249, 62", // 62.25 rounds down
        "1, 4999, 0", // 0.4999 rounds down
        "1, 5000, 1", // half a cent rounds up
        "2500, 10000, 2500",
        "2500, 20000, 2500", // never more than the payment
        "0, 250, 0",
        "-5, 250, 0",
        "2500, -1, 0",
        "2147483647, 10000, 2147483647" // no overflow
    })
    @Tag("#9121")
    void shouldTakeTheFeeInWholeCents(int amountCents, int basisPoints, int expected) {
        assertThat(PlatformFee.cents(amountCents, basisPoints)).isEqualTo(expected);
    }
}
