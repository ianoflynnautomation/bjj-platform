package com.bjjeire.api.access;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The owner's access policy. One document, id {@value #ID}. Absent means the defaults. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(AccessSettings.ENTITY_NAME)
public class AccessSettings {
    public static final String ENTITY_NAME = "accessSettings";
    public static final String ID = "access";
    public static final int DEFAULT_PAST_DUE_DAYS = 7;

    @Id
    private String id;

    @Builder.Default
    private boolean countEntriesAsAttendance = false;

    @Builder.Default
    private boolean pastDueRefuses = true;

    @Builder.Default
    private int pastDueRefuseAfterDays = DEFAULT_PAST_DUE_DAYS;

    @Builder.Default
    private Long version = 0L;
}
