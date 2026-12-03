package com.bjjeire.api.account;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * A member of the public's competing details, one per sign-in identity (data-model.md § Account). Private to its owner
 * and the organiser (FR-011): no public response is ever built from this document.
 */
@Getter
@Setter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@Document(Account.ENTITY_NAME)
public class Account {
    public static final String ENTITY_NAME = "Account";

    @Id
    private String id;

    /** Token issuer of the account tenant. With {@link #subject}, unique: the person's identity (ADR-0012). */
    private String issuer;

    private String subject;

    /** From the token's email claim, refreshed on every save. Never taken from the request body. */
    private String email;

    private String firstName;
    private String lastName;

    /** Null until the holder first gives them, at a competition sign-up (research R11). */
    private CompetitorDetails competitorDetails;

    /**
     * The token's {@code oid} claim: the person's id in the account tenant, refreshed like {@link #email}. Kept so an
     * account can be removed from the tenant without its holder's token, by the inactivity sweep (#7034) or the
     * organiser (#7031). Not personal data on its own; erased with the account.
     */
    private String directoryObjectId;

    /** The last request the holder made signed in, written at most once a day (research R9). */
    private Instant lastSignInAt;

    /** When the inactivity warning was mailed; cleared by the next sign-in (#7033). */
    private Instant inactivityWarnedAt;

    @Field("createdAt")
    private Instant createdOnUtc;

    @Field("createdBy")
    private String createdBy;

    @Field("updatedAt")
    private Instant updatedOnUtc;

    @Field("updatedBy")
    private String updatedBy;

    /** Whether the account holds everything a sign-up needs: both names and complete competitor details (FR-015). */
    public boolean isProfileComplete() {
        return hasText(firstName) && hasText(lastName) && competitorDetails != null && competitorDetails.isComplete();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
