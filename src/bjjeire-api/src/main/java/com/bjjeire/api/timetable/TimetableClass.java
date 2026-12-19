package com.bjjeire.api.timetable;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A weekly class. A one-off change edits a session, not this document. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(TimetableClass.ENTITY_NAME)
public class TimetableClass {
    public static final String ENTITY_NAME = "classes";
    public static final String GI = "gi";
    public static final String NO_GI = "no-gi";
    public static final String KIDS = "kids";
    public static final String OPEN_MAT = "open mat";
    public static final String OTHER = "other";
    public static final String BOOKING_OFF = "off";
    public static final String BOOKING_OPTIONAL = "optional";
    public static final String BOOKING_REQUIRED = "required";

    @Id
    private String id;

    private String locationId;
    private String name;
    private String discipline;

    @Builder.Default
    private List<String> coachIds = new ArrayList<>();

    private int weekday;
    private String startsAt;
    private int durationMinutes;
    private Integer capacity;

    /**
     * How many usually come, for a class with no capacity; attendance analytics measures fill against it (slice S10).
     */
    private Integer usualSize;

    private String booking;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private Long version = 0L;

    /** @return whether {@code discipline} is one this slice stores */
    public static boolean knownDiscipline(String discipline) {
        return GI.equals(discipline)
                || NO_GI.equals(discipline)
                || KIDS.equals(discipline)
                || OPEN_MAT.equals(discipline)
                || OTHER.equals(discipline);
    }

    /** @return whether {@code booking} is one this slice stores */
    public static boolean knownBooking(String booking) {
        return BOOKING_OFF.equals(booking) || BOOKING_OPTIONAL.equals(booking) || BOOKING_REQUIRED.equals(booking);
    }
}
