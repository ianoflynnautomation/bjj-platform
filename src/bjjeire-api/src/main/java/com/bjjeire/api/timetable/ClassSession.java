package com.bjjeire.api.timetable;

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

/** One occurrence of a class. {@code booked} moves only by a conditional update. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(ClassSession.ENTITY_NAME)
public class ClassSession {
    public static final String ENTITY_NAME = "classSessions";
    public static final String SCHEDULED = "scheduled";
    public static final String CANCELLED = "cancelled";
    public static final String DONE = "done";

    @Id
    private String id;

    private String classId;
    private String locationId;
    private Instant startsAt;
    private Instant endsAt;

    @Builder.Default
    private List<String> coachIds = new ArrayList<>();

    private Integer capacity;

    @Builder.Default
    private int booked = 0;

    @Builder.Default
    private String state = SCHEDULED;

    @Builder.Default
    private Long version = 0L;
}
