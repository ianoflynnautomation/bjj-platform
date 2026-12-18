package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.InvoiceMaths.Charge;
import com.bjjeire.api.billing.InvoiceMaths.Priced;
import com.bjjeire.api.billing.InvoiceMaths.TaxPolicy;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Invoice arithmetic in minor units: discounts, tax included or added, rounding half up (T101). */
@Tag("#9213")
class InvoiceMathsTest {
    private static final TaxPolicy NO_TAX = new TaxPolicy(true, Map.of());

    @Test
    void shouldTakeAPercentageOffAndRoundHalfUp() {
        Discount tenPercent = percent("d1", 1000);
        Priced priced = InvoiceMaths.price(List.of(membership(7900, tenPercent)), NO_TAX);

        assertThat(priced.lines().getFirst().amount()).isEqualTo(7110);
        assertThat(priced.discounts()).singleElement().satisfies(applied -> {
            assertThat(applied.discountId()).isEqualTo("d1");
            assertThat(applied.amount()).isEqualTo(790);
            assertThat(applied.memberId()).isEqualTo("m1");
        });
        assertThat(priced.total()).isEqualTo(7110);

        Priced rounded = InvoiceMaths.price(List.of(membership(3333, percent("d2", 1500))), NO_TAX);
        assertThat(rounded.discounts().getFirst().amount()).isEqualTo(500);
        assertThat(rounded.total()).isEqualTo(2833);
    }

    @Test
    void shouldNeverTakeAnAmountBelowZero() {
        Priced priced = InvoiceMaths.price(List.of(membership(1000, amount("d1", 1500))), NO_TAX);

        assertThat(priced.lines().getFirst().amount()).isZero();
        assertThat(priced.discounts().getFirst().amount()).isEqualTo(1000);
        assertThat(priced.total()).isZero();
    }

    @Test
    void shouldApplyDiscountsOneAfterAnother() {
        Priced priced = InvoiceMaths.price(List.of(membership(10000, percent("d1", 1000), amount("d2", 500))), NO_TAX);

        assertThat(priced.discounts()).extracting(AppliedDiscount::amount).containsExactly(1000, 500);
        assertThat(priced.total()).isEqualTo(8500);
    }

    @Test
    void shouldShowTaxInsideAPriceThatIncludesIt() {
        TaxPolicy included = new TaxPolicy(true, Map.of(InvoiceLine.MEMBERSHIP, 2300));
        Priced priced = InvoiceMaths.price(List.of(membership(12300)), included);

        InvoiceLine line = priced.lines().getFirst();
        assertThat(line.taxRate()).isEqualTo(2300);
        assertThat(line.taxAmount()).isEqualTo(2300);
        assertThat(priced.taxTotal()).isEqualTo(2300);
        assertThat(priced.total()).isEqualTo(12300);
    }

    @Test
    void shouldAddTaxToAPriceThatExcludesIt() {
        TaxPolicy excluded = new TaxPolicy(false, Map.of(InvoiceLine.MEMBERSHIP, 1350, InvoiceLine.SIGN_UP_FEE, 0));
        Priced priced = InvoiceMaths.price(
                List.of(
                        membership(1000),
                        new Charge(InvoiceLine.SIGN_UP_FEE, "ms1", "m1", "Sign-up fee", 2000, List.of())),
                excluded);

        assertThat(priced.lines()).extracting(InvoiceLine::taxAmount).containsExactly(135, 0);
        assertThat(priced.taxTotal()).isEqualTo(135);
        assertThat(priced.total()).isEqualTo(3135);
    }

    @Test
    void shouldTaxTheDiscountedAmount() {
        TaxPolicy excluded = new TaxPolicy(false, Map.of(InvoiceLine.MEMBERSHIP, 2000));
        Priced priced = InvoiceMaths.price(List.of(membership(5000, percent("d1", 5000))), excluded);

        assertThat(priced.lines().getFirst().amount()).isEqualTo(2500);
        assertThat(priced.lines().getFirst().taxAmount()).isEqualTo(500);
        assertThat(priced.total()).isEqualTo(3000);
    }

    @Test
    void shouldTotalSeveralMembersOnOneInvoice() {
        Priced priced = InvoiceMaths.price(
                List.of(
                        new Charge(InvoiceLine.MEMBERSHIP, "ms1", "child1", "Kids monthly", 4500, List.of()),
                        new Charge(InvoiceLine.MEMBERSHIP, "ms2", "child2", "Kids monthly", 4500, List.of())),
                NO_TAX);

        assertThat(priced.lines()).extracting(InvoiceLine::memberId).containsExactly("child1", "child2");
        assertThat(priced.total()).isEqualTo(9000);
    }

    @Test
    void shouldKeepADiscountForItsPeriodsOrForGood() {
        Discount twoPeriods = percent("d1", 1000);
        twoPeriods.setPeriods(2);
        Discount forGood = percent("d2", 1000);

        assertThat(InvoiceMaths.stillApplies(twoPeriods, 0)).isTrue();
        assertThat(InvoiceMaths.stillApplies(twoPeriods, 1)).isTrue();
        assertThat(InvoiceMaths.stillApplies(twoPeriods, 2)).isFalse();
        assertThat(InvoiceMaths.stillApplies(forGood, 120)).isTrue();
        Discount inactive = percent("d3", 1000);
        inactive.setActive(false);
        assertThat(InvoiceMaths.stillApplies(inactive, 0)).isFalse();
    }

    private static Charge membership(int amount, Discount... discounts) {
        return new Charge(InvoiceLine.MEMBERSHIP, "ms1", "m1", "Monthly", amount, List.of(discounts));
    }

    private static Discount percent(String id, int basisPoints) {
        return Discount.builder()
                .id(id)
                .name("Discount " + id)
                .kind(Discount.PERCENT)
                .value(basisPoints)
                .active(true)
                .build();
    }

    private static Discount amount(String id, int minorUnits) {
        return Discount.builder()
                .id(id)
                .name("Discount " + id)
                .kind(Discount.AMOUNT)
                .value(minorUnits)
                .active(true)
                .build();
    }
}
