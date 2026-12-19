package com.bjjeire.api.order;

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
import org.springframework.data.mongodb.core.mapping.Field;

/** One purchase of BJJ Éire merch, by a guest or an account holder (specs/database-contracts/merch-order.md). */
@Getter
@Setter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@Document(MerchOrder.ENTITY_NAME)
public class MerchOrder {
    public static final String ENTITY_NAME = "MerchOrder";
    public static final String CURRENCY = "EUR";

    @Id
    private String id;

    /** {@code BJE-<yyyymmdd>-<6 base32>}, the Irish date it was made. Unique. */
    private String number;

    /**
     * The account that placed the order while signed in (#7007, ADR-0019), or null for a guest order. Never returned by
     * any route. Removed when that account is deleted ({@link #releasedAt}).
     */
    private String accountId;

    /**
     * Set when the account the order belonged to was deleted (accounts User Story 5). A released order never links to
     * an account again, and its mails carry no account link (#7024, #7025).
     */
    private Instant releasedAt;

    private OrderStatus status;

    @Builder.Default
    private List<OrderLine> lines = new ArrayList<>();

    private int itemsCents;

    /** The delivery fee when the order was made (FR-017). */
    private int deliveryCents;

    private int totalCents;

    @Builder.Default
    private String currency = CURRENCY;

    /** The gym this order was placed at. One order belongs to one location. */
    private String locationId;

    /** Lower-cased. Personal data. */
    private String email;

    private DeliveryAddress address;

    /** Set while {@code AWAITING_PAYMENT}. */
    private Instant holdExpiresAt;

    private OrderPayment payment;
    private OrderRefund refund;
    private OrderDispatch dispatch;

    @Field("createdAt")
    private Instant createdOnUtc;

    private Instant expiredAt;

    /** When the refund completed. */
    private Instant refundedAt;

    /** Kept only while {@code AWAITING_PAYMENT}, for the unpaid-orders limit (research R7). */
    private String clientIp;

    /**
     * Which of the email's unpaid places this order holds, 0 to 2, while {@code AWAITING_PAYMENT} (research R7). The
     * partial unique index {@code ux_order_unpaid_email_slot} makes the limit exact under concurrency, as
     * registration's {@code unpaidSlot} does. Removed on any change of state, which frees the place.
     */
    private Integer emailSlot;

    /** The same for the client address ({@code ux_order_unpaid_ip_slot}); null when the address is unknown. */
    private Integer ipSlot;

    /** {@link OrderChannel#POS} for a desk sale; null for an order made online (spec 010 slice S9). */
    private OrderChannel channel;

    /** The desk sale a {@code POS} order records; unique ({@code ux_order_sale}). */
    private String saleId;

    /** The TTL index removes the order then: {@code paidAt} + 6 years, or {@code expiredAt} + 30 days (R11). */
    private Instant retainUntil;
}
