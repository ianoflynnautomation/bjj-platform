package com.bjjeire.api.memberhealth;

import java.time.LocalDate;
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
 * One adult member's health label, its reasons and the labels they had before (spec 010 slice S12). Shown only to staff
 * with {@code INSIGHTS_VIEW}, never to the member. A child has none. An opted-out member keeps only {@code optedOut}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MemberHealth.ENTITY_NAME)
public class MemberHealth {
    public static final String ENTITY_NAME = "memberHealth";

    @Id
    private String id;

    private String memberId;
    /** The member's home location when it was worked out. */
    private String locationId;
    /** {@code thriving}, {@code steady} or {@code drifting}; absent when the member opted out. */
    private String label;

    @Builder.Default
    private boolean optedOut = false;

    @Builder.Default
    private List<HealthRules.Reason> reasons = new ArrayList<>();

    /** The location's local day of the run that wrote it. */
    private LocalDate computedOn;

    /** Each day the label changed, oldest first, over the last 26 weeks; the entry before that is kept too. */
    @Builder.Default
    private List<HistoryEntry> history = new ArrayList<>();

    /**
     * A label from a given day.
     *
     * @param on the day it was first given
     * @param label the label
     */
    public record HistoryEntry(LocalDate on, String label) {}
}
