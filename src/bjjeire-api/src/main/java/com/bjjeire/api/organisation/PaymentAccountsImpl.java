package com.bjjeire.api.organisation;

import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.PlatformFee;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.PaymentsProperties;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/** Reads the payee for a sale from {@link OrganisationSettings} and {@link OrganisationLocation}. */
@Service
public class PaymentAccountsImpl implements PaymentAccounts {
    private final MongoTemplate mongoTemplate;
    private final int feeBasisPoints;
    private final String configuredSlug;

    public PaymentAccountsImpl(MongoTemplate mongoTemplate, PaymentsProperties payments, BjjEireProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.feeBasisPoints = payments.feeBasisPoints();
        this.configuredSlug = properties.organisation().slug();
    }

    @Override
    public PaymentRoute routeFor(String locationId, int amountCents) {
        OrganisationSettings settings = settings();
        String account;
        if (settings != null && settings.getPaymentMode() == PaymentMode.PER_LOCATION) {
            OrganisationLocation location =
                    locationId == null ? null : mongoTemplate.findById(locationId, OrganisationLocation.class);
            account = location == null ? null : location.getStripeAccountId();
            if (account == null) {
                throw ApiProblems.conflict(
                        ProblemTypes.PAYMENT_ACCOUNT_MISSING,
                        "This location cannot take payments yet: its payment account is not connected. Nothing was"
                                + " charged.");
            }
        } else {
            // Before the organisation connects its central account, sales are taken on the platform's own, as before.
            account = settings == null ? null : settings.getStripeAccountId();
        }
        return new PaymentRoute(account, PlatformFee.cents(amountCents, feeBasisPoints), slug(settings), locationId);
    }

    @Override
    public PaymentRoute refundRoute(String stripeAccount, String locationId) {
        return new PaymentRoute(stripeAccount, 0, slug(settings()), locationId);
    }

    private String slug(OrganisationSettings settings) {
        if (settings != null
                && settings.getSlug() != null
                && !settings.getSlug().isBlank()) {
            return settings.getSlug();
        }
        return configuredSlug.isBlank() ? null : configuredSlug;
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }
}
