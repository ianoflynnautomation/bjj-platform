package com.bjjeire.api.billing;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Money given back against one payment, by a staff member with {@code REFUND}. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Refund.ENTITY_NAME)
public class Refund {
    public static final String ENTITY_NAME = "refunds";
    public static final String PENDING = "pending";
    public static final String SUCCEEDED = "succeeded";
    public static final String FAILED = "failed";

    @Id
    private String id;

    private String paymentId;
    private String invoiceId;
    private String locationId;
    private int amount;
    private String currency;
    private String reason;
    private String byStaffId;
    private String processorRef;
    private String status;
    private Instant at;

    @Builder.Default
    private Long version = 0L;
}
