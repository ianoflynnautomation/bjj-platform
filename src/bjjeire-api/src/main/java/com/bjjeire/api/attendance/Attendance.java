package com.bjjeire.api.attendance;

import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One member present once. A class records at most one row per member and session. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Attendance.ENTITY_NAME)
public class Attendance {
    public static final String ENTITY_NAME = "attendance";
    public static final String KIOSK = "kiosk";
    public static final String CODE = "code";
    public static final String APP = "app";
    public static final String ROLL_CALL = "rollCall";
    public static final String FRONT_DESK = "frontDesk";

    @Id
    private String id;

    private String memberId;
    private String sessionId;
    private String locationId;
    private Instant at;
    /** The local date of {@code at} at the location. Indexes read this, not the instant. */
    private LocalDate sessionDate;

    private String method;
    private String opId;
    private AttendanceOverride override;
}
