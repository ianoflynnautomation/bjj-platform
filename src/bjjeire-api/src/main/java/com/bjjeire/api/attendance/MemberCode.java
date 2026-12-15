package com.bjjeire.api.attendance;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The hash of a member's printable code. The code is recomputed; this document only proves it is current. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(MemberCode.ENTITY_NAME)
public class MemberCode {
    public static final String ENTITY_NAME = "memberCodes";

    @Id
    private String id;

    private String memberId;
    private String staticCodeHash;
    private int generation;
    private Instant revokedAt;
}
