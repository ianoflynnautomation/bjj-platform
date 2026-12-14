package com.bjjeire.api.membership;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A payment against a membership. A hand payment uses {@code processor = none} so billing can read the same collection
 * later.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(GymPayment.ENTITY_NAME)
public class GymPayment {
    public static final String ENTITY_NAME = "payments";
    public static final String PROCESSOR_NONE = "none";
    public static final String PENDING = "pending";
    public static final String SUCCEEDED = "succeeded";
    public static final String FAILED = "failed";
    public static final String CASH = "cash";
    public static final String BANK_TRANSFER = "bankTransfer";
    public static final String OTHER = "other";

    @Id
    private String id;

    private String membershipId;
    private String memberId;
    private String locationId;
    private String processor;
    private String method;
    private int amount;
    private String currency;
    private String status;
    private Instant at;
    private String recordedBy;

    @Builder.Default
    private Long version = 0L;

    /** @return whether staff may record this method by hand */
    public static boolean handMethod(String method) {
        return CASH.equals(method) || BANK_TRANSFER.equals(method) || OTHER.equals(method);
    }
}
