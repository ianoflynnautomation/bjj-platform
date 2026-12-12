package com.bjjeire.api.organisation;

import com.bjjeire.api.common.GeoCoordinates;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One gym of the organisation. Named apart from {@link com.bjjeire.api.common.Location}, which is a competition's venue
 * and already the OpenAPI schema {@code Location}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(OrganisationLocation.ENTITY_NAME)
public class OrganisationLocation {
    public static final String ENTITY_NAME = "Location";

    @Id
    private String id;

    private String name;
    private LocationAddress address;
    private GeoCoordinates coordinates;
    private String timeZone;
    private String currency;

    @Builder.Default
    private LocationState state = LocationState.OPEN;

    /** The payee when the organisation pays per location. Unused until the payments slice. */
    private String stripeAccountId;

    /** An account whose onboarding started but which Stripe does not yet report as able to charge (#9120). */
    private String pendingStripeAccountId;

    /**
     * The Stripe idempotency key for creating this payee's account: organisation slug, payee and a random nonce, set
     * once before the first create. Stripe scopes keys to the platform account every organisation and environment
     * shares, so a key without both would collide.
     */
    private String stripeAccountRequestKey;

    private Instant closedAt;

    @Builder.Default
    private Long version = 0L;
}
