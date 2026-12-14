package com.bjjeire.api.member;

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

/** One person who trains. A child is any member under 18. Erasure keeps the id. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Member.ENTITY_NAME)
public class Member {
    public static final String ENTITY_NAME = "members";
    public static final String ACTIVE = "active";
    public static final String INACTIVE = "inactive";
    public static final String DELETED = "deleted";

    @Id
    private String id;

    private String athleteId;
    private String name;
    private String email;
    private String phone;
    private String dateOfBirth;
    /** Set only when {@code email} is absent. Unique among members who are not deleted. */
    private String identityKey;

    private String homeLocationId;
    private String payerId;

    @Builder.Default
    private List<String> guardianIds = new ArrayList<>();

    private MemberWaiver waiver;

    @Builder.Default
    private boolean insightsOptOut = false;

    @Builder.Default
    private String state = INACTIVE;

    private Instant createdAt;

    @Builder.Default
    private Long version = 0L;
}
