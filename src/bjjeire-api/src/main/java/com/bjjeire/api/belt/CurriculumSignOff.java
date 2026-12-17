package com.bjjeire.api.belt;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A coach confirming a member can do a curriculum technique. One per member and item. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(CurriculumSignOff.ENTITY_NAME)
public class CurriculumSignOff {
    public static final String ENTITY_NAME = "curriculumSignOffs";

    @Id
    private String id;

    private String memberId;
    private String curriculumItemId;
    private String byStaffId;
    private LocalDate on;
}
