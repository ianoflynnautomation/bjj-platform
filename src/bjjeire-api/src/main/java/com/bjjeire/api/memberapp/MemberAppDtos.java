package com.bjjeire.api.memberapp;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Commands and responses for the members' app (spec 010 slice S8). */
public final class MemberAppDtos {
    private MemberAppDtos() {}

    /** @param p256dh the browser public key @param auth the auth secret */
    public record KeysCommand(
            @NotBlank String p256dh, @NotBlank String auth) {}

    /**
     * Register this phone.
     *
     * @param endpoint the push service URL, https
     * @param keys the browser's keys
     */
    public record SubscribeCommand(
            @NotBlank String endpoint, @NotNull @Valid KeysCommand keys) {}

    /** Which of the four notices to send. Each is required so a missing one cannot turn a kind back on by accident. */
    public record KindsCommand(
            @NotNull Boolean booking,
            @NotNull Boolean waitlist,
            @NotNull Boolean payment,
            @NotNull Boolean promotion) {}

    /**
     * One registered phone.
     *
     * @param id the subscription id
     * @param endpoint the push service URL
     */
    public record PushSubscriptionDto(String id, String endpoint, KindsDto kinds) {}

    /** The four switches, as stored. */
    public record KindsDto(boolean booking, boolean waitlist, boolean payment, boolean promotion) {
        static KindsDto from(PushSubscription.Kinds kinds) {
            return new KindsDto(kinds.isBooking(), kinds.isWaitlist(), kinds.isPayment(), kinds.isPromotion());
        }

        static KindsDto from(NotificationPreference preference) {
            return new KindsDto(
                    preference.isBooking(), preference.isWaitlist(), preference.isPayment(), preference.isPromotion());
        }

        static KindsDto allOn() {
            return new KindsDto(true, true, true, true);
        }
    }

    /**
     * One organisation the athlete can open.
     *
     * @param current whether this is the organisation the request reached
     */
    public record OrganisationChoiceDto(String id, String name, String url, String logoUrl, boolean current) {}

    /** The signed-in athlete and the organisations they can choose. */
    public record AthleteOrganisationsDto(String athleteId, List<OrganisationChoiceDto> organisations) {}
}
