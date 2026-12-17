package com.bjjeire.api.belt;

import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One stripe or belt a person awarded. Immutable: a correction is a new promotion that supersedes it. */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Promotion.ENTITY_NAME)
public class Promotion {
    public static final String ENTITY_NAME = "promotions";
    public static final String COACH = "coach";
    public static final String IMPORT = "import";

    @Id
    private String id;

    private String memberId;
    private String beltSystemId;
    private String fromRank;
    private Integer fromStripes;
    private String toRank;
    private int toStripes;
    private LocalDate on;
    private String byStaffId;
    private String locationId;
    private String supersedes;
    private String source;
    private Instant recordedAt;
}
