package com.bjjeire.api.staff;

import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffSessionDto;
import java.time.Instant;
import tools.jackson.databind.JsonNode;

/** Staff sign-in, refresh and sign-out (spec 007 FR-003, research R9). */
public interface StaffSessionService {
    /** Mails a 15-minute sign-in link when {@code email} is an active login; says nothing either way. */
    void requestLink(String email);

    /** Signs in with a mailed link: an invitation, a sign-in link, or a support link. 401 when it is not valid. */
    SignedIn redeemLink(String token);

    PasskeyOptionsDto passkeyOptions();

    /** Signs in with a passkey. 401 when the answer does not verify or the login is not active. */
    SignedIn signInWithPasskey(String ceremonyId, JsonNode credential);

    /** Exchanges the refresh token for a new session. 401 when it is not valid; reuse ends the session. */
    SignedIn refresh(String refreshToken);

    void signOut(String refreshToken);

    /** Local development only (ADR-0014): signs in as {@code email}, or the first owner, without a passkey. */
    SignedIn localSignIn(String email);

    /**
     * A new session: the body, and the refresh token for the cookie.
     *
     * @param refreshExpiresAt when the sign-in ends; the cookie's lifetime
     */
    record SignedIn(StaffSessionDto session, String refreshToken, Instant refreshExpiresAt) {}
}
