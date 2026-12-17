package com.bjjeire.api.belt;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** What one step needs (FR-031). An unset field asks for nothing. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(RankRequirement.ENTITY_NAME)
public class RankRequirement {
    public static final String ENTITY_NAME = "rankRequirements";

    @Id
    private String id;

    private String beltSystemId;
    private RankStep step;
    private Integer minClasses;
    private Integer minWeeksAtRank;
    private Integer minAge;

    @Builder.Default
    private List<String> curriculumItemIds = new ArrayList<>();

    @Builder.Default
    private Long version = 0L;
}
