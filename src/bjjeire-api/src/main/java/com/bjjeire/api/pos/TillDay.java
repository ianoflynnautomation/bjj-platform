package com.bjjeire.api.pos;

import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One location's front-desk day (#9253, specs/database-contracts/till-day.md). The first sale of the day opens it; a
 * manager closes it with the cash counted, and its figures are fixed from then on.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(TillDay.ENTITY_NAME)
public class TillDay {
    public static final String ENTITY_NAME = "tillDays";
    public static final String OPEN = "open";
    public static final String CLOSED = "closed";

    @Id
    private String id;

    private String locationId;
    private LocalDate day;
    private String state;
    private String openedBy;
    private Instant openedAt;
    private String closedBy;
    private Instant closedAt;
    private int openingFloat;
    private int cardTotal;
    private int cashTotal;
    private int refunds;
    private int cashRefunds;
    private int expectedCash;
    private Integer cashCounted;
    private Integer difference;

    @Builder.Default
    private Long version = 0L;
}
