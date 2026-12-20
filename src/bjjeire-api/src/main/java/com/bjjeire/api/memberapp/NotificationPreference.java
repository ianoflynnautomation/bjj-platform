package com.bjjeire.api.memberapp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Which notices to send by email when no phone can take them. One document per member. Absent means every kind is on,
 * so a phone without Web Push still hears about bookings until the member turns a kind off.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(NotificationPreference.ENTITY_NAME)
public class NotificationPreference {
    public static final String ENTITY_NAME = "notificationPreferences";

    @Id
    private String id;

    private String memberId;
    private boolean booking;
    private boolean waitlist;
    private boolean payment;
    private boolean promotion;

    /** @return whether email should carry {@code kind} */
    public boolean allows(String kind) {
        return switch (kind) {
            case "booking" -> booking;
            case "waitlist" -> waitlist;
            case "payment" -> payment;
            case "promotion" -> promotion;
            default -> false;
        };
    }
}
