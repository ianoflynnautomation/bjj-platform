package com.bjjeire.api.memberapp;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One phone registered for Web Push. {@code endpoint} is unique across members. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(PushSubscription.ENTITY_NAME)
public class PushSubscription {
    public static final String ENTITY_NAME = "pushSubscriptions";

    @Id
    private String id;

    private String memberId;
    private String endpoint;
    private Keys keys;
    private Kinds kinds;
    private Instant createdAt;
    private Instant lastFailureAt;

    /** The browser's encryption keys. Stored so a later notice can be pushed. */
    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Keys {
        private String p256dh;
        private String auth;
    }

    /** Which notices this phone wants. Each one can be off on its own (FR-072). */
    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Kinds {
        private boolean booking;
        private boolean waitlist;
        private boolean payment;
        private boolean promotion;

        /** Every kind on, which is how a new phone starts. */
        public static Kinds allOn() {
            return Kinds.builder()
                    .booking(true)
                    .waitlist(true)
                    .payment(true)
                    .promotion(true)
                    .build();
        }

        /** @return whether this phone wants {@code kind} */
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
}
