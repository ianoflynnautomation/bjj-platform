package com.bjjeire.api.belt;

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

/** The ranks the organisation awards, defined once. Each location lists the systems it uses (FR-030). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(BeltSystem.ENTITY_NAME)
public class BeltSystem {
    public static final String ENTITY_NAME = "beltSystems";
    public static final String ADULT = "adult";
    public static final String KIDS = "kids";
    public static final String CUSTOM = "custom";

    @Id
    private String id;

    private String name;
    private String kind;
    /** {@code adult} or {@code kids} on the two systems written on first use; null on a custom one. */
    private String seedKey;

    @Builder.Default
    private List<BeltRank> ranks = new ArrayList<>();

    @Builder.Default
    private List<String> locationIds = new ArrayList<>();

    private Instant createdAt;

    @Builder.Default
    private Long version = 0L;

    /** Whether {@code locationId} uses this system. */
    public boolean usedAt(String locationId) {
        return locationIds != null && locationIds.contains(locationId);
    }
}
