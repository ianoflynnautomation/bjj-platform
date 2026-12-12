package com.bjjeire.api.organisation;

import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.StripeSecrets;
import com.bjjeire.api.config.BjjEireProperties;
import com.stripe.StripeClient;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.StripeException;
import com.stripe.model.Account;
import com.stripe.model.AccountLink;
import com.stripe.model.Event;
import com.stripe.net.RequestOptions;
import com.stripe.param.AccountCreateParams;
import com.stripe.param.AccountLinkCreateParams;
import com.stripe.param.AccountRetrieveParams;
import com.stripe.param.EventRetrieveParams;
import org.springframework.stereotype.Component;

/**
 * Stripe Connect through the official SDK (research R10). New accounts are created with controller properties equal to
 * a Standard account's, which is what Stripe recommends now that account types are deprecated for new integrations, and
 * are onboarded through an Account Link. OAuth is not used.
 */
@Component
public class StripeConnectGatewayImpl implements StripeConnectGateway {
    private final StripeClient client;
    private final boolean configured;

    public StripeConnectGatewayImpl(BjjEireProperties properties) {
        String key = properties.stripe().secretKey();
        this.configured = StripeSecrets.isConfigured(key);
        this.client = new StripeClient(configured ? key : "sk_unconfigured");
    }

    @Override
    public String createAccount(String country, String email, String idempotencyKey) {
        requireConfigured();
        AccountCreateParams.Builder params = AccountCreateParams.builder()
                .setCountry(country)
                .setController(AccountCreateParams.Controller.builder()
                        .setStripeDashboard(AccountCreateParams.Controller.StripeDashboard.builder()
                                .setType(AccountCreateParams.Controller.StripeDashboard.Type.FULL)
                                .build())
                        .setFees(AccountCreateParams.Controller.Fees.builder()
                                .setPayer(AccountCreateParams.Controller.Fees.Payer.ACCOUNT)
                                .build())
                        .setLosses(AccountCreateParams.Controller.Losses.builder()
                                .setPayments(AccountCreateParams.Controller.Losses.Payments.STRIPE)
                                .build())
                        .setRequirementCollection(AccountCreateParams.Controller.RequirementCollection.STRIPE)
                        .build());
        if (email != null && !email.isBlank()) {
            params.setEmail(email);
        }
        try {
            Account account = client.v1()
                    .accounts()
                    .create(
                            params.build(),
                            RequestOptions.builder()
                                    .setIdempotencyKey(idempotencyKey)
                                    .build());
            return account.getId();
        } catch (StripeException failed) {
            throw failure("Stripe refused the connected account", failed);
        }
    }

    @Override
    public String onboardingLink(String accountId, String refreshUrl, String returnUrl) {
        requireConfigured();
        try {
            AccountLink link = client.v1()
                    .accountLinks()
                    .create(AccountLinkCreateParams.builder()
                            .setAccount(accountId)
                            .setType(AccountLinkCreateParams.Type.ACCOUNT_ONBOARDING)
                            .setRefreshUrl(refreshUrl)
                            .setReturnUrl(returnUrl)
                            .build());
            return link.getUrl();
        } catch (StripeException failed) {
            throw failure("Stripe refused the onboarding link", failed);
        }
    }

    @Override
    public boolean chargesEnabled(String accountId) {
        requireConfigured();
        try {
            Account account = client.v1()
                    .accounts()
                    .retrieve(accountId, AccountRetrieveParams.builder().build(), RequestOptions.getDefault());
            return Boolean.TRUE.equals(account.getChargesEnabled());
        } catch (StripeException failed) {
            throw failure("Stripe could not report the account", failed);
        }
    }

    @Override
    public String fetchEvent(String eventId, String account) {
        requireConfigured();
        try {
            Event event = client.v1()
                    .events()
                    .retrieve(eventId, EventRetrieveParams.builder().build(), PaymentRoute.onAccount(account));
            // The body exactly as Stripe served it, so the handlers read it as they read a signed webhook.
            return event.getLastResponse() == null
                    ? event.toJson()
                    : event.getLastResponse().body();
        } catch (StripeException failed) {
            throw failure("Stripe could not serve the event", failed);
        }
    }

    private void requireConfigured() {
        if (!configured) {
            throw new ConnectGatewayException(
                    "Stripe is not configured: STRIPE_SECRET_KEY is blank or a placeholder", null, false);
        }
    }

    private static ConnectGatewayException failure(String what, StripeException failed) {
        boolean notFound = failed instanceof InvalidRequestException invalid
                && ("resource_missing".equals(invalid.getCode())
                        || Integer.valueOf(404).equals(invalid.getStatusCode()));
        return new ConnectGatewayException(what + ": " + failed.getMessage(), failed, notFound);
    }
}
