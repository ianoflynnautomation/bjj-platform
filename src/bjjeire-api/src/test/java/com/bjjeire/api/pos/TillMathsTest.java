package com.bjjeire.api.pos;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The till's arithmetic only; closing against the day's sales is {@code TillDayIT}'s ({@code #9253}). */
class TillMathsTest {

    @Test
    @Tag("#9253")
    void shouldExpectTheFloatPlusCashLessCashRefunds() {
        assertThat(TillMaths.expectedCash(5000, 1000, 200)).isEqualTo(5800);
    }

    @Test
    @Tag("#9253")
    void shouldGiveANegativeDifferenceWhenTheDrawerIsShort() {
        assertThat(TillMaths.difference(5750, 5800)).isEqualTo(-50);
        assertThat(TillMaths.difference(5900, 5800)).isEqualTo(100);
        assertThat(TillMaths.difference(5800, 5800)).isZero();
    }
}
