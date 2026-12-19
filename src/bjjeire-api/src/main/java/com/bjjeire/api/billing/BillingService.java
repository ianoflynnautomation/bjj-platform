package com.bjjeire.api.billing;

import com.bjjeire.api.billing.BillingDtos.ApplyDiscountCommand;
import com.bjjeire.api.billing.BillingDtos.BillingHistoryDto;
import com.bjjeire.api.billing.BillingDtos.BillingRefundCommand;
import com.bjjeire.api.billing.BillingDtos.BillingRefundDto;
import com.bjjeire.api.billing.BillingDtos.BillingSettingsDto;
import com.bjjeire.api.billing.BillingDtos.DiscountDto;
import com.bjjeire.api.billing.BillingDtos.HostedPageDto;
import com.bjjeire.api.billing.BillingDtos.MembershipDiscountsDto;
import com.bjjeire.api.billing.BillingDtos.MyBillingDto;
import com.bjjeire.api.billing.BillingDtos.SaveBillingSettingsCommand;
import com.bjjeire.api.billing.BillingDtos.SaveDiscountCommand;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import java.util.List;
import java.util.Optional;

/** Gym billing (spec 010 slice S6, ADR-0033). Every feature reads and writes money through here. */
public interface BillingService {
    /**
     * Checks a join can be paid before anything is stored: a connected account at the location.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code payment-account-missing}
     */
    void requirePaymentAccount(String locationId);

    /**
     * @param code what the joiner typed, any case; null for none
     * @return the active discount with that code for the plan, or empty for no code
     * @throws org.springframework.web.server.ResponseStatusException 400 {@code DISCOUNT_UNKNOWN}
     */
    Optional<Discount> discountForJoin(String code, String planId);

    /**
     * Makes the payer's processor customer and a hosted page to save a method on. Called before the join is stored, so
     * a processor that cannot be reached stores nothing.
     *
     * @return the hosted page
     */
    HostedPageDto startSetup(Payer payer, String locationId, String successUrl, String cancelUrl);

    /**
     * Raises a charge outside the membership schedule, such as a private lesson or a late fee, to the member's payer.
     * The next billing run charges it. The same kind and reference raise one invoice however often this is called.
     *
     * @return the invoice id, or empty when the member has no payer
     */
    Optional<String> raiseCharge(OneOffCharge charge);

    /**
     * Voids a charge {@link #raiseCharge} raised, when nothing was collected for it yet.
     *
     * @return true when it is void or was never raised; false when it was paid or a payment is on its way, and a refund
     *     is then the way to give it back
     */
    boolean voidCharge(String kind, String refId);

    /**
     * A charge outside the membership schedule.
     *
     * @param kind an {@link InvoiceLine} kind: {@code privateLesson} or {@code lateFee}
     * @param refId the booking it is for
     * @param amount minor units in {@code currency}
     */
    record OneOffCharge(
            String kind,
            String refId,
            String memberId,
            String locationId,
            String description,
            int amount,
            String currency) {}

    /**
     * Raises a front-desk sale's invoice as a draft, priced with the location's tax rules (slice S9, #9250). The
     * billing run never charges it; the desk takes it in cash or on a reader. The same sale raises one invoice.
     */
    DeskInvoice raiseDesk(DeskCharge charge);

    /** @return true when the sale's draft invoice is void, or already was; false once money was taken */
    boolean voidDesk(String invoiceId);

    /**
     * Records cash for a desk invoice and marks it paid.
     *
     * @param paymentId the id the payment is stored under, chosen by the caller so it can find the payment again
     * @throws org.springframework.web.server.ResponseStatusException 409 when the invoice is no longer a draft
     */
    void payDeskCash(String invoiceId, String paymentId);

    /**
     * Sends a desk invoice to a paired reader. Only the processor's event, read back by id, confirms it; it ends as
     * {@link PaymentSucceeded} or {@link PaymentFailed}.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 when a payment is already on its way or done,
     *     503 when the processor cannot be reached
     */
    void startDeskCard(String invoiceId, String paymentId, String readerRef);

    /** @return true when the reader payment is cancelled and can no longer succeed; false when it went through */
    boolean cancelDeskCard(String paymentId, String readerRef);

    /**
     * @return the reader as the processor knows it on the location's payment account
     * @throws org.springframework.web.server.ResponseStatusException 400 {@code READER_UNKNOWN}
     */
    PaymentProcessor.ReaderInfo readReader(String locationId, String readerRef);

    /** @return card and cash taken and refunds given (not failed) for these desk invoices */
    DeskFigures deskFigures(List<String> invoiceIds);

    /**
     * One line of a desk sale.
     *
     * @param amount minor units, quantity included
     * @param taxKind the {@link InvoiceLine} kind whose location rate applies when {@code taxRate} is null
     * @param taxRate basis points of the item's own rate, or null
     */
    record DeskLine(String description, int amount, String taxKind, Integer taxRate) {}

    /** @param memberId who it is sold to, or null for a walk-in */
    record DeskCharge(String saleId, String locationId, String memberId, String currency, List<DeskLine> lines) {}

    /** @param lines in the order of the charge's lines */
    record DeskInvoice(String invoiceId, List<InvoiceLine> lines, int taxTotal, int total) {}

    /** Minor units. */
    record DeskFigures(int cardTotal, int cashTotal, int refunds, int cashRefunds) {}

    /** @return the first period's invoice id for memberships opened together, or empty when nothing is due yet */
    Optional<String> raiseFirst(List<Membership> memberships);

    /** @return everything the member was billed, paid and given back; needs {@code MONEY_FIGURES} */
    BillingHistoryDto history(String memberId);

    /** @return the refund, needs {@code REFUND} */
    BillingRefundDto refund(String paymentId, BillingRefundCommand command);

    List<DiscountDto> discounts();

    DiscountDto createDiscount(SaveDiscountCommand command);

    DiscountDto updateDiscount(String id, SaveDiscountCommand command);

    /** @return the discounts the membership now takes each period */
    MembershipDiscountsDto applyDiscount(String membershipId, ApplyDiscountCommand command);

    BillingSettingsDto settings(String locationId);

    BillingSettingsDto saveSettings(String locationId, SaveBillingSettingsCommand command);

    /** @return the signed-in payer's invoices and payments; empty when the account pays for no one */
    MyBillingDto mine(String athleteId);

    /** @return a hosted page to save a new method on */
    HostedPageDto updateMyPaymentMethod(String athleteId);

    /** @return a hosted page to pay one of the payer's open or past-due invoices now */
    HostedPageDto payMyInvoice(String athleteId, String invoiceId);
}
