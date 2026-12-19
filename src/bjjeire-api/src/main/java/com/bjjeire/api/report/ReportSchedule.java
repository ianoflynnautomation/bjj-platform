package com.bjjeire.api.report;

import java.time.Instant;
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
 * A saved report mailed to staff on a weekly or monthly day (spec 010 slice S10). Each recipient's role and locations
 * are read when it is sent. {@code lastSentPeriod} is claimed before mailing, so a period is sent once.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(ReportSchedule.ENTITY_NAME)
public class ReportSchedule {
    public static final String ENTITY_NAME = "reportSchedules";
    public static final String WEEKLY = "weekly";
    public static final String MONTHLY = "monthly";

    @Id
    private String id;

    private String name;
    private String report;
    private String dimension;

    @Builder.Default
    private List<String> locationIds = new ArrayList<>();

    @Builder.Default
    private List<String> recipientStaffIds = new ArrayList<>();

    private String cadence;
    private int day;
    private String lastSentPeriod;
    private String createdBy;
    private Instant createdAt;

    @Builder.Default
    private Long version = 0L;
}
