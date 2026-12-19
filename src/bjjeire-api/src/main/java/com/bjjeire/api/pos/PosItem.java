package com.bjjeire.api.pos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Something the desk sells that is neither a plan nor a merch product, such as a drink (FR-050). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(PosItem.ENTITY_NAME)
public class PosItem {
    public static final String ENTITY_NAME = "posItems";

    @Id
    private String id;

    private String locationId;
    private String name;

    /** Minor units in the location's currency. */
    private int price;

    /** Basis points. */
    private int taxRate;

    private boolean active;

    @Builder.Default
    private Long version = 0L;
}
