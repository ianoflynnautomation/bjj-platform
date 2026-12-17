package com.bjjeire.api.belt;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The rank a member holds in one system, at every location of the organisation (FR-035). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MemberRank.ENTITY_NAME)
public class MemberRank {
    public static final String ENTITY_NAME = "memberRanks";

    @Id
    private String id;

    private String memberId;
    private String beltSystemId;
    private String rank;
    private int stripes;
    /** The date of the last promotion. Time at rank and classes count from it. */
    private LocalDate since;
    /** The promotion that set this rank. A competing write matches on it and loses. */
    private String promotionId;

    private RankReadiness readiness;
}
