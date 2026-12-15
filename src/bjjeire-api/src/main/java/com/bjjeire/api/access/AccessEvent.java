package com.bjjeire.api.access;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One attempt to enter. Written while Facility access is on, and kept when it is switched off. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(AccessEvent.ENTITY_NAME)
public class AccessEvent {
    public static final String ENTITY_NAME = "accessEvents";
    public static final String ALLOWED = "allowed";
    public static final String REFUSED = "refused";
    public static final String OVERRIDDEN = "overridden";
    public static final String NOT_COVERED = "notCovered";
    public static final String OUTSIDE_HOURS = "outsideHours";
    public static final String PAST_DUE = "pastDue";
    public static final String FROZEN = "frozen";
    public static final String CANCELLED = "cancelled";
    public static final String UNKNOWN_CODE = "unknownCode";

    @Id
    private String id;

    private String memberId;
    private String checkInPointId;
    private String locationId;
    /** The class occurrence, when the attempt named one. */
    private String sessionId;

    private Instant at;
    private String outcome;
    private String reason;
    private String opId;
}
