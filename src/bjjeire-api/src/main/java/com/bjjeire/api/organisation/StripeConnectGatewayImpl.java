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
import com.stripe.param.AccountLinkCreateParams;
import com.stripe.param.AccountRetrieveParams;
import com.stripe.param.EventRetrieveParams;
import com.stripe.param.v2.core.AccountCreateParams;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Stripe Connect through the official SDK (research R10). New accounts are created through Accounts v2, because Stripe
 * refuses {@code POST /v1/accounts} to platforms that signed up for Connect recently, with settings equal to a Standard
 * account's. Everything else stays on v1, which accepts and reports v2 accounts: the Account Link, the
 * {@code charges_enabled} read and the {@code account.updated} event. OAuth is not used.
 */
@Component
public class StripeConnectGatewayImpl implements StripeConnectGateway {
    private final StripeClient client;
    private final boolean configured;

    @Autowired
    public StripeConnectGatewayImpl(BjjEireProperties properties) {
        String key = properties.stripe().secretKey();
        this.configured = StripeSecrets.isConfigured(key);
        this.client = new StripeClient(configured ? key : "sk_unconfigured");
    }

    /** For tests: a client that talks to a stand-in for Stripe. */
    StripeConnectGatewayImpl(StripeClient client) {
        this.configured = true;
        this.client = client;
    }

    @Override
    public String createAccount(String country, String email, String idempotencyKey) {
        requireConfigured();
        AccountCreateParams.Builder params = AccountCreateParams.builder()
                .setIdentity(AccountCreateParams.Identity.builder()
                        .setCountry(country)
                        .build())
                .setDashboard(AccountCreateParams.Dashboard.FULL)
                .setDefaults(AccountCreateParams.Defaults.builder()
                        .setResponsibilities(AccountCreateParams.Defaults.Responsibilities.builder()
                                .setFeesCollector(AccountCreateParams.Defaults.Responsibilities.FeesCollector.STRIPE)
                                .setLossesCollector(
                                        AccountCreateParams.Defaults.Responsibilities.LossesCollector.STRIPE)
                                .build())
                        .build())
                .setConfiguration(AccountCreateParams.Configuration.builder()
                        .setMerchant(AccountCreateParams.Configuration.Merchant.builder()
                                .setCapabilities(AccountCreateParams.Configuration.Merchant.Capabilities.builder()
                                        .setCardPayments(
                                                AccountCreateParams.Configuration.Merchant.Capabilities.CardPayments
                                                        .builder()
                                                        .setRequested(true)
                                                        .build())
                                        .build())
                                .build())
                        .build());
        if (email != null && !email.isBlank()) {
            params.setContactEmail(email);
        }
        try {
            return client.v2()
                    .core()
                    .accounts()
                    .create(
                            params.build(),
                            RequestOptions.builder()
                                    .setIdempotencyKey(idempotencyKey)
                                    .build())
                    .getId();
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
                    "Stripe is not configured: STRIPE_SECRET_KEY is blank or a placeholder", null, false, false);
        }
    }

    /** A 4xx, except a clash with a request still running (409) and rate limiting (429), which are worth retrying. */
    private static boolean refused(Integer status) {
        return status != null && status >= 400 && status < 500 && status != 409 && status != 429;
    }

    private static ConnectGatewayException failure(String what, StripeException failed) {
        boolean notFound = failed instanceof InvalidRequestException invalid
                && ("resource_missing".equals(invalid.getCode())
                        || Integer.valueOf(404).equals(invalid.getStatusCode()));
        return new ConnectGatewayException(
                what + ": " + failed.getMessage(), failed, notFound, refused(failed.getStatusCode()));
    }
}
