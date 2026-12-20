package com.bjjeire.api.memberapp;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One notice already handed to the member app. The id is {@code kind:sourceId}, so a redelivered event does not send
 * again (ADR-0017).
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MemberAppDelivery.ENTITY_NAME)
public class MemberAppDelivery {
    public static final String ENTITY_NAME = "memberAppDeliveries";

    @Id
    private String id;

    private Instant at;

    /** @return the id that makes a second delivery of the same notice a no-op */
    public static String idFor(String kind, String sourceId) {
        return kind + ":" + sourceId;
    }
}
