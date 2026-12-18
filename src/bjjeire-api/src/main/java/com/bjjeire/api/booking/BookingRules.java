package com.bjjeire.api.booking;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One location's booking rules. A location with no document uses {@link #defaults}: a 12-hour cancellation window, no
 * late rule, a 2-hour waitlist cut-off and one trial per person (research § Deferred).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(BookingRules.ENTITY_NAME)
public class BookingRules {
    public static final String ENTITY_NAME = "bookingRules";
    public static final String NONE = "none";
    public static final String USE_CREDIT = "useCredit";
    public static final String FEE = "fee";

    /** The location id. */
    @Id
    private String id;

    @Builder.Default
    private int cancelWindowHours = 12;

    @Builder.Default
    private String lateRule = NONE;

    /** Minor units, in the location's currency; used by the {@code fee} rule. */
    @Builder.Default
    private int lateFee = 0;

    @Builder.Default
    private int waitlistCutOffHours = 2;

    @Builder.Default
    private int trialLimit = 1;

    @Builder.Default
    private Long version = 0L;

    /** @return the rules a location has before its owner saves any */
    public static BookingRules defaults(String locationId) {
        return BookingRules.builder().id(locationId).build();
    }

    /** @return whether {@code rule} is one this record stores */
    public static boolean knownRule(String rule) {
        return NONE.equals(rule) || USE_CREDIT.equals(rule) || FEE.equals(rule);
    }
}
