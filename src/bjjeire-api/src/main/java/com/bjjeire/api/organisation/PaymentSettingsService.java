package com.bjjeire.api.organisation;

import com.bjjeire.api.organisation.PaymentDtos.OnboardingCommand;
import com.bjjeire.api.organisation.PaymentDtos.OnboardingLinkDto;
import com.bjjeire.api.organisation.PaymentDtos.PaymentSettingsDto;
import com.bjjeire.api.organisation.PaymentDtos.SwitchPaymentModeCommand;
import java.util.Optional;

/** The owner's payment accounts and mode (spec 007 #9120, #9123, #9125). */
public interface PaymentSettingsService {
    /** The payees and their state. Asks Stripe about any payee still pending, and connects it once it can charge. */
    Optional<PaymentSettingsDto> get();

    /** Starts or resumes Stripe onboarding for the central account or one location's. */
    OnboardingLinkDto startOnboarding(OnboardingCommand command);

    /** Switches between central and per-location accounts. Payments already taken keep their account. */
    Optional<PaymentSettingsDto> switchMode(SwitchPaymentModeCommand command);

    /** Stripe reported a change to a connected account ({@code account.updated}). Ignores accounts it does not know. */
    void onAccountUpdated(String accountId, boolean chargesEnabled);

    /** Whether {@code accountId} is, or is being connected as, one of this organisation's payees. */
    boolean isKnownAccount(String accountId);
}
