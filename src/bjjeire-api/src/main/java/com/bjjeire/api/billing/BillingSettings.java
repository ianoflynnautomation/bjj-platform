package com.bjjeire.api.billing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One location's billing rules: whether its prices include tax and the rate per line kind, the retry days after a
 * failed charge, and the methods payers may save. A location with no document uses {@link #defaults}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(BillingSettings.ENTITY_NAME)
public class BillingSettings {
    public static final String ENTITY_NAME = "billingSettings";

    /** The location id. */
    @Id
    private String id;

    @Builder.Default
    private boolean pricesIncludeTax = true;

    /** Basis points per {@link InvoiceLine} kind; a missing kind is untaxed. */
    @Builder.Default
    private Map<String, Integer> taxRates = new LinkedHashMap<>();

    @Builder.Default
    private List<Integer> retryDays = new ArrayList<>(RetrySchedule.DEFAULT_DAYS);

    @Builder.Default
    private List<String> methods = new ArrayList<>(List.of(Payment.CARD, Payment.WALLET));

    @Builder.Default
    private Long version = 0L;

    /** @return the rules a location has before its owner saves any */
    public static BillingSettings defaults(String locationId) {
        return BillingSettings.builder().id(locationId).build();
    }

    /** @return the tax rules as the invoice maths reads them */
    public InvoiceMaths.TaxPolicy taxPolicy() {
        return new InvoiceMaths.TaxPolicy(pricesIncludeTax, taxRates == null ? Map.of() : taxRates);
    }
}
