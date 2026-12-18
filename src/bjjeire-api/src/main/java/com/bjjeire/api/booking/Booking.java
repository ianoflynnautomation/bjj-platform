package com.bjjeire.api.booking;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A place in a class session or a private lesson, for a member or a trial visitor ({@code prospect}). While the booking
 * holds or waits for a place, {@code activeKey} is set and unique, so one person cannot hold two places in a session.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Booking.ENTITY_NAME)
public class Booking {
    public static final String ENTITY_NAME = "bookings";
    public static final String BOOKED = "booked";
    public static final String WAITLISTED = "waitlisted";
    public static final String CANCELLED = "cancelled";
    public static final String LATE_CANCELLED = "lateCancelled";
    public static final String ATTENDED = "attended";
    public static final String NO_SHOW = "noShow";

    public static final String BY_MEMBER = "member";
    public static final String BY_PAYER = "payer";
    public static final String BY_STAFF = "staff";
    public static final String BY_VISITOR = "visitor";

    /** A private lesson to pay by hand, an invoice raised through billing, or nothing to pay. */
    public static final String PAY_TO_PAY = "toPay";

    public static final String PAY_INVOICED = "invoiced";
    public static final String PAY_FREE = "free";

    @Id
    private String id;

    private String sessionId;
    private String privateSlotId;
    private String locationId;

    /** When the session or lesson starts and ends, copied at booking; the sweep reads {@code endsAt}. */
    private Instant startsAt;

    private Instant endsAt;
    private String memberId;
    private Prospect prospect;
    private String bookedBy;
    private String state;

    /** Set while the booking holds or waits for a place: the session or slot, and who. Unique. */
    private String activeKey;

    /** When the booking joined the waitlist; the waitlist is ordered by it. */
    private Instant waitlistedAt;

    /** The class-pack membership a credit was taken from, until it is given back. */
    private String creditMembershipId;

    /** The cancellation rule shown when the booking was made (#9242). */
    private String rule;

    /** A late-cancel or no-show fee, minor units, in the location's currency. */
    private Integer fee;

    private String feeInvoiceId;

    /** Private lessons only: {@code toPay}, {@code invoiced} or {@code free}. */
    private String payment;

    private String paymentInvoiceId;

    /** Trials only: the member the visitor became. */
    private String convertedMemberId;

    /** Trials only: when the visitor was offered membership after the class. */
    private Instant followUpSentAt;

    private Instant createdAt;
    private Instant cancelledAt;

    @Builder.Default
    private Long version = 0L;

    /**
     * A trial visitor: name and email only.
     *
     * @param email as typed, for mail
     * @param emailKey trimmed and lower-cased, for the trial limit and conversion
     */
    public record Prospect(String name, String email, String emailKey) {}
}
