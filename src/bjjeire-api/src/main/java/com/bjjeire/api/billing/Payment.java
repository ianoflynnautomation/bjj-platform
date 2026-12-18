package com.bjjeire.api.billing;

import java.time.Instant;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One payment in the gym's ledger (ADR-0033). A hand payment, recorded while Billing is off, has {@code processor =
 * none} and names its membership; a processor payment names its invoice. Reports read both alike. A processor payment
 * is {@code succeeded} only after the processor's event is re-read by id.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Payment.ENTITY_NAME)
public class Payment {
    public static final String ENTITY_NAME = "payments";
    public static final String PROCESSOR_NONE = "none";
    public static final String STRIPE = "stripe";
    public static final String PENDING = "pending";
    public static final String SUCCEEDED = "succeeded";
    public static final String FAILED = "failed";
    public static final String CARD = "card";
    public static final String WALLET = "wallet";
    public static final String SEPA_DEBIT = "sepaDebit";
    public static final String BACS_DEBIT = "bacsDebit";
    public static final String ACH_DEBIT = "achDebit";
    public static final String TERMINAL = "terminal";
    public static final String CASH = "cash";
    public static final String BANK_TRANSFER = "bankTransfer";
    public static final String OTHER = "other";

    /** Methods a payer can save online. Terminal readers are the desk's (slice S9). */
    public static final Set<String> ONLINE_METHODS = Set.of(CARD, WALLET, SEPA_DEBIT, BACS_DEBIT, ACH_DEBIT);

    @Id
    private String id;

    /** Set for a hand payment against one membership. */
    private String membershipId;

    private String memberId;
    private String invoiceId;
    private String payerId;
    private String locationId;
    private String processor;
    private String method;
    private int amount;

    /** Minor units reserved for refunds that are pending or succeeded; never more than {@code amount}. */
    private int refunded;

    private String currency;
    private int applicationFee;
    private String processorRef;

    /** The connected account the processor took it on; a refund goes back the same way (ADR-0025). */
    private String processorAccount;

    private String failureCode;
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
