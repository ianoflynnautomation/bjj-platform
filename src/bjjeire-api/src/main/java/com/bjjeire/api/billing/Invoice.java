package com.bjjeire.api.billing;

import java.time.Instant;
import java.time.LocalDate;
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
 * What one payer owes one location for one billing period: a line per member and charge. {@code runKey} is unique, so a
 * period is raised once however many copies of the billing run start (ADR-0033). A front-desk sale's invoice is
 * {@code draft} until the desk takes the money, may have no payer, and is never charged by the run (slice S9).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Invoice.ENTITY_NAME)
public class Invoice {
    public static final String ENTITY_NAME = "invoices";
    public static final String DRAFT = "draft";
    public static final String OPEN = "open";
    public static final String PAID = "paid";
    public static final String PAST_DUE = "pastDue";
    public static final String VOID = "void";
    public static final String REFUNDED = "refunded";
    public static final String PARTIALLY_REFUNDED = "partiallyRefunded";
    /** The {@code runKey} prefix of a front-desk sale's invoice (slice S9). */
    public static final String DESK_SALE = "sale|";

    @Id
    private String id;

    private String runKey;
    private String payerId;
    private String locationId;

    @Builder.Default
    private List<String> membershipIds = new ArrayList<>();

    @Builder.Default
    private List<InvoiceLine> lines = new ArrayList<>();

    @Builder.Default
    private List<AppliedDiscount> discounts = new ArrayList<>();

    private int taxTotal;
    private int total;
    private int refunded;
    private String currency;
    private LocalDate periodStart;
    private Instant issuedAt;
    private LocalDate dueOn;
    private String status;

    @Builder.Default
    private List<ChargeAttempt> attempts = new ArrayList<>();

    /** The day the next charge is tried; null while a payment is pending, and once paid or past due. */
    private LocalDate nextAttemptOn;

    @Builder.Default
    private Long version = 0L;

    /** @return whether this is a front-desk sale's invoice: paid at the desk, never charged by the billing run */
    public boolean deskSale() {
        return runKey != null && runKey.startsWith(DESK_SALE);
    }

    /** @return the line's price before its discounts; only a membership line takes any */
    int amountBeforeDiscounts(InvoiceLine line) {
        if (!InvoiceLine.MEMBERSHIP.equals(line.kind())) {
            return line.amount();
        }
        return line.amount()
                + discounts.stream()
                        .filter(discount -> line.refId().equals(discount.refId()))
                        .mapToInt(AppliedDiscount::amount)
                        .sum();
    }

    /** @return the attempts as a reader sees them: once the invoice is paid, the one still pending is what paid it */
    List<ChargeAttempt> attemptsShown() {
        boolean paid = PAID.equals(status) || PARTIALLY_REFUNDED.equals(status) || REFUNDED.equals(status);
        return attempts.stream()
                .map(attempt -> paid && ChargeAttempt.PENDING.equals(attempt.outcome())
                        ? new ChargeAttempt(attempt.at(), attempt.paymentId(), ChargeAttempt.SUCCEEDED, null)
                        : attempt)
                .toList();
    }
}
