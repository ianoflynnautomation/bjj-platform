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
