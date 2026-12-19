package com.bjjeire.api.organisation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The one settings document for the organisation this API serves (spec 007 slice 4). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(OrganisationSettings.ENTITY_NAME)
public class OrganisationSettings {
    public static final String ENTITY_NAME = "OrganisationSettings";

    @Id
    private String id;

    /** Lower case, immutable after the move creates it. */
    private String slug;

    private String name;
    private String logoUrl;
    private String faviconUrl;
    private String contactEmail;

    @Builder.Default
    private PaymentMode paymentMode = PaymentMode.CENTRAL;

    /** Set once Stripe reports charges enabled. Unused until the payments slice. */
    private String stripeAccountId;

    /** An account whose onboarding started but which Stripe does not yet report as able to charge (#9120). */
    private String pendingStripeAccountId;

    /**
     * The Stripe idempotency key for creating this payee's account: organisation slug, payee and a random nonce, set
     * once before the first create. Stripe scopes keys to the platform account every organisation and environment
     * shares, so a key without both would collide.
     */
    private String stripeAccountRequestKey;

    /** The last day of the financial year; absent means 31 December (spec 010 slice S11). */
    private FinancialYearEnd financialYearEnd;

    @Builder.Default
    private Long version = 0L;
}
