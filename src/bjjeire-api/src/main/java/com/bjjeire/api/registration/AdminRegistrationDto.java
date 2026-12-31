package com.bjjeire.api.registration;

import com.bjjeire.api.competition.Belt;
import com.bjjeire.api.competition.DivisionDto;
import com.bjjeire.api.competition.Gender;
import java.time.Instant;
import java.time.LocalDate;

/**
 * One row of the organiser's sign-up list (FR-006). Admin only: these fields never appear in a public response. For a
 * coach or front desk the email, phone, date of birth, gender, belt, amount, Stripe account and platform fee are null
 * (spec 007 FR-001b, #9107).
 *
 * @param competitionId the competition the sign-up is for, so a list across competitions can link to each (#8003)
 * @param competitionName that competition's name, so a list across competitions names each row without a second request
 *     (#8003); null once the competition is gone
 * @param email null once the competitor deleted their account
 * @param division null when the division has since been removed
 * @param paymentUnconfirmed Stripe reports the session paid but no webhook confirmed it: resolve by hand
 * @param academyKey the key academy points group by, which the team-name merge takes ({@code name:team x}); null for no
 *     academy
 * @param affiliationKey the key affiliation points group by; null for none
 * @param profileMismatch the profile's belt or gender no longer fits the division
 * @param currency the currency the fee was charged in. A list across competitions cannot take it from one competition
 *     (#9113)
 * @param stripeAccount the connected Stripe account the fee was paid into; null for the platform's own account, before
 *     the organisation connected one (spec 007 slice 6)
 * @param applicationFeeCents the platform fee taken on the payment; 0 while the rate is 0%
 */
public record AdminRegistrationDto(
        String registrationId,
        String competitionId,
        String competitionName,
        String displayName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        Gender gender,
        Belt belt,
        String academy,
        String affiliation,
        String academyKey,
        String affiliationKey,
        DivisionDto division,
        RegistrationStatus status,
        Integer amountCents,
        PaymentStatus paymentStatus,
        RefundStatus refundStatus,
        boolean paymentUnconfirmed,
        boolean profileMismatch,
        Instant createdAt,
        String currency,
        String stripeAccount,
        Integer applicationFeeCents) {}
