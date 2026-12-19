package com.bjjeire.api.pos;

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

/**
 * One front-desk sale (spec 010 slice S9, specs/database-contracts/sale.md). Its money is a draft invoice in the gym's
 * ledger until the desk takes it (ADR-0033). Every move of {@code state} is one conditional write.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Sale.ENTITY_NAME)
public class Sale {
    public static final String ENTITY_NAME = "sales";
    public static final String OPEN = "open";
    public static final String AWAITING_READER = "awaitingReader";
    public static final String COMPLETED = "completed";
    public static final String CANCELLED = "cancelled";

    @Id
    private String id;

    private String locationId;
    private String tillDayId;
    private String memberId;

    @Builder.Default
    private List<SaleLine> lines = new ArrayList<>();

    private String invoiceId;
    private String paymentId;
    private String readerId;
    private String method;
    private String state;
    private String failureCode;
    private int taxTotal;
    private int total;
    private String currency;
    private String soldBy;
    private Instant at;
    private Instant completedAt;
    private Instant receiptSentAt;

    /** When its merch was handed to the shop: {@link StockSold} is published once, with this write. */
    private Instant stockHandedAt;

    @Builder.Default
    private Long version = 0L;
}
