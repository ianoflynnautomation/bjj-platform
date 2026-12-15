package com.bjjeire.api.attendance;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A paired kiosk. The device token itself is never stored, only its hash and id. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(CheckInPoint.ENTITY_NAME)
public class CheckInPoint {
    public static final String ENTITY_NAME = "checkInPoints";
    public static final String KIOSK = "kiosk";

    @Id
    private String id;

    private String locationId;
    private String kind;
    private String name;
    private String deviceTokenHash;
    private String tokenId;
    private String pairedBy;
    private Instant revokedAt;
}
