package com.bjjeire.api.billing;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * An owner's discount: a percentage (basis points) or an amount (minor units), for a number of periods or for good
 * ({@code periods} null), on chosen plans or all ({@code planIds} empty). {@code code} is what a joiner types; it is
 * stored upper case and unique when present.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Discount.ENTITY_NAME)
public class Discount {
    public static final String ENTITY_NAME = "discounts";
    public static final String PERCENT = "percent";
    public static final String AMOUNT = "amount";

    @Id
    private String id;

    private String name;
    private String code;
    private String kind;
    private int value;
    private Integer periods;

    @Builder.Default
    private List<String> planIds = new ArrayList<>();

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private Long version = 0L;

    /** @return whether it may be used with {@code planId} */
    public boolean coversPlan(String planId) {
        return planIds == null || planIds.isEmpty() || planIds.contains(planId);
    }
}
