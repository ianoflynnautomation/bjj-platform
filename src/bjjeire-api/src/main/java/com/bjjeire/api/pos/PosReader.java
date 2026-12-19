package com.bjjeire.api.pos;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A card reader paired to a location (FR-054). It is registered in the organisation's own payment account; pairing
 * stores its id once the processor confirms the account has it.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(PosReader.ENTITY_NAME)
public class PosReader {
    public static final String ENTITY_NAME = "posReaders";

    @Id
    private String id;

    private String locationId;
    private String label;
    private String processorRef;
    private String deviceType;
    private Instant pairedAt;
    private String pairedBy;
}
