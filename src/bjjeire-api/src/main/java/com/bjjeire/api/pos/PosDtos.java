package com.bjjeire.api.pos;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Point of sale's wire shape (spec 010 slice S9). Amounts are minor units of {@code currency}. */
public final class PosDtos {
    private PosDtos() {}

    /**
     * One sale and where its payment stands.
     *
     * @param state {@code open}, {@code awaitingReader}, {@code completed} or {@code cancelled}
     * @param method {@code cash} or {@code terminal}, once paid
     * @param paymentId the latest payment tried
     * @param failureCode why the last card attempt failed; the sale is open again to retry, take cash or cancel
     */
    public record SaleDto(
            String id,
            String locationId,
            String tillDayId,
            String memberId,
            String memberName,
            List<SaleLineDto> lines,
            int taxTotal,
            int total,
            String currency,
            String state,
            String method,
            String paymentId,
            String readerId,
            String invoiceId,
            String failureCode,
            Instant at,
            Instant completedAt,
            Instant receiptSentAt,
            Long version) {}

    /**
     * @param kind {@code dropIn}, {@code classPack}, {@code membership}, {@code product} or {@code other}
     * @param taxRate basis points
     * @param membershipId for a plan, the membership the sale opens
     */
    public record SaleLineDto(
            String kind,
            String refId,
            String sizeId,
            String description,
            int quantity,
            int unitPrice,
            int amount,
            int taxRate,
            int taxAmount,
            String membershipId) {}

    /** Starts a sale. A plan needs a member; the till day of the location's today opens with the first sale. */
    public record StartSaleCommand(
            @NotBlank @ValidObjectId String locationId,
            @ValidObjectId String memberId,
            @NotEmpty @Size(max = 20) List<@Valid @NotNull SaleLineCommand> lines) {}

    /**
     * @param kind {@code dropIn}, {@code classPack}, {@code membership} (a fixed-term plan), {@code product} or
     *     {@code other}
     * @param refId the plan, product or point-of-sale item
     * @param sizeId required for a product
     */
    public record SaleLineCommand(
            @NotBlank String kind,
            @NotBlank @ValidObjectId String refId,
            String sizeId,
            @Min(1) @Max(10) int quantity) {}

    /** @param readerId a reader paired to the sale's location */
    public record CardPaymentCommand(
            @NotBlank @ValidObjectId String readerId) {}

    /** @param email where to send it; empty for the member's payer, or the member */
    public record ReceiptCommand(@Email @Size(max = 254) String email) {}

    /**
     * A till day. While it is open the figures are worked out from its sales now; once closed they are fixed.
     *
     * @param refunds refunds of the day's sales, card and cash
     * @param expectedCash {@code openingFloat + cashTotal - cashRefunds}
     * @param difference {@code cashCounted - expectedCash}, negative when short; null while open
     * @param pendingSales sales still open or waiting on a reader
     */
    public record TillDayDto(
            String id,
            String locationId,
            LocalDate day,
            String state,
            String currency,
            int salesCount,
            int pendingSales,
            int cardTotal,
            int cashTotal,
            int refunds,
            int cashRefunds,
            int openingFloat,
            int expectedCash,
            Integer cashCounted,
            Integer difference,
            Instant openedAt,
            Instant closedAt,
            Long version) {}

    /** Closes a till day. A stale version is 409. */
    public record CloseTillDayCommand(
            @Min(0) @Max(10_000_000) int openingFloat,
            @Min(0) @Max(10_000_000) int cashCounted,
            @NotNull Long version) {}

    public record PosItemDto(
            String id, String locationId, String name, int price, int taxRate, boolean active, Long version) {}

    /** @param taxRate basis points @param version required on update; a stale one is 409 */
    public record SavePosItemCommand(
            @NotBlank @ValidObjectId String locationId,
            @NotBlank @Size(max = 80) String name,
            @Min(0) @Max(1_000_000) int price,
            @Min(0) @Max(10_000) int taxRate,
            boolean active,
            Long version) {}

    public record PosReaderDto(String id, String locationId, String label, String processorRef, String deviceType) {}

    /** @param processorRef the reader's id in the organisation's payment account, such as {@code tmr_…} */
    public record PairReaderCommand(
            @NotBlank @ValidObjectId String locationId,
            @NotBlank @Size(max = 60) String label,
            @NotBlank @Size(max = 100) String processorRef) {}

    /** What the desk can sell at one location. */
    public record PosCatalogueDto(
            String locationId,
            String currency,
            List<PosPlanDto> plans,
            List<PosProductDto> products,
            List<PosItemDto> items,
            List<PosReaderDto> readers) {}

    /**
     * @param saleKind the sale line kind this plan sells as: {@code dropIn}, {@code classPack} or {@code membership}
     */
    public record PosPlanDto(String id, String name, String saleKind, int price) {}

    public record PosProductDto(String id, String name, int price, List<PosSizeDto> sizes) {}

    /** @param available on the shelf and not held by an online checkout */
    public record PosSizeDto(String sizeId, int available) {}
}
