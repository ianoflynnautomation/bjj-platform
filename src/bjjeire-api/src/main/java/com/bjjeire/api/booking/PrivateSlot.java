package com.bjjeire.api.booking;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A time a coach offers for a private lesson. It moves from {@code open} to {@code booked} by a conditional update. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(PrivateSlot.ENTITY_NAME)
public class PrivateSlot {
    public static final String ENTITY_NAME = "privateSlots";
    public static final String OPEN = "open";
    public static final String BOOKED = "booked";

    @Id
    private String id;

    /** The coach's staff login id. */
    private String coachId;

    private String locationId;
    private Instant startsAt;
    private int durationMinutes;

    /** Minor units, in {@code currency}; zero for a free lesson. */
    private int price;

    private String currency;

    @Builder.Default
    private String state = OPEN;

    private String bookingId;

    @Builder.Default
    private Long version = 0L;
}
