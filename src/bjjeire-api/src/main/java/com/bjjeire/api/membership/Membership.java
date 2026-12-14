package com.bjjeire.api.membership;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One member on one plan. The join location decides where a hand payment belongs. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Membership.ENTITY_NAME)
public class Membership {
    public static final String ENTITY_NAME = "memberships";
    public static final String TRIAL = "trial";
    public static final String ACTIVE = "active";
    public static final String FROZEN = "frozen";
    public static final String PAST_DUE = "pastDue";
    public static final String CANCELLING = "cancelling";
    public static final String CANCELLED = "cancelled";
    public static final String ENDED = "ended";
    public static final String MANUAL = "manual";
    public static final String PROCESSOR = "processor";

    @Id
    private String id;

    private String memberId;
    private String planId;
    private String soldAtLocationId;
    private LocalDate startsOn;
    private LocalDate endsOn;
    private String state;
    private Integer classesLeft;
    private LocalDate nextBillingOn;
    private String billingMode;

    @Builder.Default
    private Long version = 0L;
}
