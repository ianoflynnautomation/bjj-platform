package com.bjjeire.api.belt;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A technique a requirement can ask a coach to sign off. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(CurriculumItem.ENTITY_NAME)
public class CurriculumItem {
    public static final String ENTITY_NAME = "curriculumItems";

    @Id
    private String id;

    private String beltSystemId;
    private String name;
    private String link;
}
