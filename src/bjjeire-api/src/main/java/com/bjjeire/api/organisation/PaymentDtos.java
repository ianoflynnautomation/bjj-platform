package com.bjjeire.api.organisation;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Wire shapes for the owner's payment settings (spec 007 slice 6). */
public final class PaymentDtos {
    private PaymentDtos() {}

    /**
     * The owner's view of where money goes.
     *
     * @param mode which payees new sales use
     * @param feeBasisPoints the platform fee on every payment; 0 is "0%" (FR-011)
     * @param central the organisation's central account, used in {@code CENTRAL} mode
     * @param locations one per location, open first, used in {@code PER_LOCATION} mode
     * @param version the organisation's version, for the mode switch
     */
    public record PaymentSettingsDto(
            PaymentMode mode, int feeBasisPoints, PayeeDto central, List<PayeeDto> locations, Long version) {}

    /**
     * One account money can be paid into.
     *
     * @param locationId null for the central account
     * @param name the organisation's or the location's name
     * @param stripeAccountId set once connected
     * @param sellingBlocked true when, in the current mode, nothing can be sold here until this account is connected
     *     (#9123)
     */
    public record PayeeDto(
            String locationId,
            String name,
            PayeeState state,
            String stripeAccountId,
            LocationState locationState,
            boolean sellingBlocked) {}

    /** @param locationId the location to connect; null for the central account */
    public record OnboardingCommand(@ValidObjectId String locationId) {}

    /** @param url Stripe's hosted onboarding page; single use, expires in minutes */
    public record OnboardingLinkDto(String url) {}

    /**
     * @param confirm must be true: the owner confirms that sales from now on go to the other accounts (FR-017)
     * @param version the organisation's version from the last read; stale is 409
     */
    public record SwitchPaymentModeCommand(
            @NotNull PaymentMode mode,
            Boolean confirm,
            @NotNull Long version) {}
}
