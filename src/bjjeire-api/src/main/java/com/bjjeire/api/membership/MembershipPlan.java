package com.bjjeire.api.membership;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A plan a member can join. The price is stored per location. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MembershipPlan.ENTITY_NAME)
public class MembershipPlan {
    public static final String ENTITY_NAME = "membershipPlans";
    public static final String RECURRING = "recurring";
    public static final String FIXED_TERM = "fixedTerm";
    public static final String CLASS_PACK = "classPack";
    public static final String DROP_IN = "dropIn";
    public static final String FREE = "free";
    public static final String WEEK = "week";
    public static final String MONTH = "month";
    public static final String YEAR = "year";

    @Id
    private String id;

    private String name;
    private String kind;

    @Builder.Default
    private List<String> locationIds = new ArrayList<>();

    @Builder.Default
    private List<PlanPrice> prices = new ArrayList<>();

    private String period;
    private Integer termPeriods;
    private Integer classCount;
    private Integer signUpFee;

    @Builder.Default
    private int trialDays = 0;

    @Builder.Default
    private List<AccessWindow> accessWindows = new ArrayList<>();

    @Builder.Default
    private boolean anyOpenHours = false;

    private PlanCancellation cancellation;
    private PlanFreeze freeze;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private Long version = 0L;
}
