package com.bjjeire.api.billing;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Gym billing's wire shape (spec 010 slice S6). Amounts are minor units of {@code currency}. */
public final class BillingDtos {
    private BillingDtos() {}

    /**
     * One invoice, with its lines, discounts and every charge attempt.
     *
     * @param status {@code draft}, {@code open}, {@code paid}, {@code pastDue}, {@code void}, {@code refunded} or
     *     {@code partiallyRefunded}
     * @param refunded minor units given back so far
     */
    public record InvoiceDto(
            String id,
            String payerId,
            String locationId,
            LocalDate periodStart,
            LocalDate dueOn,
            Instant issuedAt,
            String status,
            List<InvoiceLine> lines,
            List<AppliedDiscount> discounts,
            int taxTotal,
            int total,
            int refunded,
            String currency,
            List<ChargeAttempt> attempts,
            LocalDate nextAttemptOn) {}

    /**
     * One payment, by a processor or by hand.
     *
     * @param processor {@code stripe} or {@code none}
     * @param status {@code pending}, {@code succeeded} or {@code failed}
     */
    public record BillingPaymentDto(
            String id,
            String invoiceId,
            String membershipId,
            String memberId,
            String locationId,
            String processor,
            String method,
            int amount,
            String currency,
            String status,
            String failureCode,
            Instant at) {}

    /** @param status {@code pending}, {@code succeeded} or {@code failed} */
    public record BillingRefundDto(
            String id,
            String paymentId,
            String invoiceId,
            int amount,
            String currency,
            String reason,
            String status,
            Instant at) {}

    /** Everything a member has been billed, paid and given back (#9215). */
    public record BillingHistoryDto(
            String memberId,
            List<InvoiceDto> invoices,
            List<BillingPaymentDto> payments,
            List<BillingRefundDto> refunds) {}

    /**
     * @param kind {@code percent} (value in basis points) or {@code amount} (value in minor units)
     * @param periods how many billing periods it lasts; null for good
     * @param planIds the plans it is for; empty for every plan
     */
    public record DiscountDto(
            String id,
            String name,
            String code,
            String kind,
            int value,
            Integer periods,
            List<String> planIds,
            boolean active,
            long version) {}

    /** What an owner or manager sends to add or replace a discount. {@code version} is required to replace. */
    public record SaveDiscountCommand(
            @NotBlank @Size(max = 80) String name,
            @Size(max = 40) String code,
            @NotBlank String kind,
            @NotNull @Positive Integer value,
            @Positive Integer periods,
            List<@ValidObjectId String> planIds,
            @NotNull Boolean active,
            Long version) {}

    public record ApplyDiscountCommand(
            @NotBlank @ValidObjectId String discountId) {}

    /** The discounts a membership takes each period. */
    public record MembershipDiscountsDto(String membershipId, List<String> discountIds) {}

    /** @param amount minor units, at most what is left of the payment */
    public record BillingRefundCommand(
            @NotNull @Positive Integer amount,
            @Size(max = 200) String reason) {}

    /**
     * One location's billing rules.
     *
     * @param taxRates basis points per line kind
     * @param retryDays days after the due date a failed charge is tried again; then the membership is past due
     * @param methods methods payers may save: {@code card}, {@code wallet}, {@code sepaDebit}, {@code bacsDebit},
     *     {@code achDebit}
     */
    public record BillingSettingsDto(
            String locationId,
            boolean pricesIncludeTax,
            Map<String, Integer> taxRates,
            List<Integer> retryDays,
            List<String> methods,
            long version) {}

    public record SaveBillingSettingsCommand(
            @NotNull Boolean pricesIncludeTax,
            Map<String, Integer> taxRates,
            @NotNull List<Integer> retryDays,
            @NotEmpty List<String> methods) {}

    /**
     * The signed-in payer's billing. Empty lists when the account pays for no one.
     *
     * @param paymentMethod the saved method's kind ({@code card} …), never its number; null when none is saved
     */
    public record MyBillingDto(
            String payerId, String paymentMethod, List<InvoiceDto> invoices, List<BillingPaymentDto> payments) {}

    /** A processor's hosted page: save a payment method, or pay an invoice. */
    public record HostedPageDto(String url) {}
}
