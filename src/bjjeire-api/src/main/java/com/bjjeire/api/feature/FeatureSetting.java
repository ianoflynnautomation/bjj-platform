package com.bjjeire.api.feature;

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

/** One organisation feature switch. Entitlement is configuration, not a field (ADR-0032). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(FeatureSetting.ENTITY_NAME)
public class FeatureSetting {
    public static final String ENTITY_NAME = "featureSettings";

    @Id
    private String id;

    /** Wire name. Unique in the one tenant database. */
    private String feature;

    /** {@code off}, {@code allLocations} or {@code chosenLocations}. */
    private String scope;

    @Builder.Default
    private List<String> locationIds = new ArrayList<>();

    @Builder.Default
    private boolean agent = false;

    /** Set when the plan dropped this feature and it still has a scope other than off. */
    private Instant readOnlyUntil;

    private String updatedBy;
    private Instant updatedAt;

    @Builder.Default
    private Long version = 0L;
}
