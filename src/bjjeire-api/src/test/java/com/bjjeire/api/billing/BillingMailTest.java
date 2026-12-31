package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The lines on a receipt add up to its total ({@code #9213}). */
@Tag("#9213")
class BillingMailTest {
    private static final Discount NINE_OFF = Discount.builder()
            .id("d1")
            .name("Loyalty")
            .kind("amount")
            .value(900)
            .active(true)
            .build();

    @Test
    void shouldListTheMembershipBeforeItsDiscountAndLeaveTheSignUpFeeAlone() {
        assertThat(receipt(new InvoiceMaths.TaxPolicy(true, Map.of())))
                .contains("Monthly: 47.00 EUR\nSign-up fee: 20.00 EUR\nLoyalty: -9.00 EUR\nTotal paid: 58.00 EUR\n");
    }

    @Test
    void shouldSayWhenTheTaxIsAlreadyInThePrices() {
        Map<String, Integer> rates = Map.of(InvoiceLine.MEMBERSHIP, 2300);

        assertThat(receipt(new InvoiceMaths.TaxPolicy(true, rates)))
                .contains("Tax included: 7.11 EUR\nTotal paid: 58.00 EUR\n");
        assertThat(receipt(new InvoiceMaths.TaxPolicy(false, rates)))
                .contains("Tax: 8.74 EUR\nTotal paid: 66.74 EUR\n");
    }

    private static String receipt(InvoiceMaths.TaxPolicy tax) {
        InvoiceMaths.Priced priced = InvoiceMaths.price(
                List.of(
                        new InvoiceMaths.Charge(InvoiceLine.MEMBERSHIP, "s1", "m1", "Monthly", 4700, List.of(NINE_OFF)),
                        new InvoiceMaths.Charge(InvoiceLine.SIGN_UP_FEE, "s1", "m1", "Sign-up fee", 2000, List.of())),
                tax);
        Invoice invoice = Invoice.builder()
                .lines(priced.lines())
                .discounts(priced.discounts())
                .taxTotal(priced.taxTotal())
                .total(priced.total())
                .currency("EUR")
                .periodStart(LocalDate.of(2026, 6, 1))
                .build();
        return BillingMail.receipt("payer@example.test", "Aoife", invoice, Map.of())
                .body();
    }
}
