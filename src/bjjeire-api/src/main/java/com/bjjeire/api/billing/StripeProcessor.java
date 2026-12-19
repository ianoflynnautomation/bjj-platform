package com.bjjeire.api.billing;

import com.bjjeire.api.common.PaymentRoute;
import com.bjjeire.api.common.StripeMetadata;
import com.bjjeire.api.common.StripeSecrets;
import com.bjjeire.api.config.BjjEireProperties;
import com.stripe.StripeClient;
import com.stripe.exception.CardException;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.PaymentIntent;
import com.stripe.model.PaymentMethod;
import com.stripe.model.checkout.Session;
import com.stripe.model.terminal.Reader;
import com.stripe.net.RequestOptions;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.terminal.ReaderProcessPaymentIntentParams;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Stripe behind the {@link PaymentProcessor} port (ADR-0033). Every call is made on the organisation's or location's
 * connected account, as a direct charge with the platform fee on each charge (ADR-0025). Every object carries
 * {@code bjjeireKind = gymBilling} so its events come back to billing and nowhere else (ADR-0016). The only class
 * outside the pre-gym packages that imports {@code com.stripe} ({@code ProcessorBoundaryTest}).
 */
@Slf4j
@Component
public class StripeProcessor implements PaymentProcessor {
    static final String AUTHENTICATION_REQUIRED = "authentication_required";

    private final StripeClient client;
    private final boolean configured;

    public StripeProcessor(BjjEireProperties properties) {
        String key = properties.stripe().secretKey();
        this.configured = StripeSecrets.isConfigured(key);
        this.client = new StripeClient(configured ? key : "sk_unconfigured");
    }

    @Override
    public String name() {
        return Payment.STRIPE;
    }

    @Override
    public String createCustomer(CustomerRequest request) {
        requireConfigured();
        try {
            Customer customer = client.v1()
                    .customers()
                    .create(
                            CustomerCreateParams.builder()
                                    .setName(request.name())
                                    .setEmail(request.email())
                                    .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                                    .putMetadata("payerId", request.payerId())
                                    .putAllMetadata(request.route().metadata())
                                    .build(),
                            request.route().requestOptions("customer-" + request.payerId()));
            return customer.getId();
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe refused the customer: " + failed.getMessage(), failed);
        }
    }

    @Override
    public HostedSession setupPaymentMethod(SetupRequest request) {
        requireConfigured();
        try {
            Session session = client.v1()
                    .checkout()
                    .sessions()
                    .create(setupParams(request), request.route().requestOptions(null));
            return new HostedSession(session.getId(), session.getUrl());
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe refused the setup session: " + failed.getMessage(), failed);
        }
    }

    @Override
    public ChargeResult chargeOffSession(ChargeRequest request) {
        requireConfigured();
        try {
            PaymentIntent intent = client.v1()
                    .paymentIntents()
                    .create(offSessionParams(request), request.route().requestOptions(request.paymentId()));
            return switch (intent.getStatus()) {
                case "requires_action" ->
                    new ChargeResult(ChargeResult.Outcome.ACTION_REQUIRED, intent.getId(), AUTHENTICATION_REQUIRED);
                case "requires_payment_method", "canceled" ->
                    new ChargeResult(ChargeResult.Outcome.FAILED, intent.getId(), lastError(intent));
                default -> new ChargeResult(ChargeResult.Outcome.PROCESSING, intent.getId(), null);
            };
        } catch (CardException declined) {
            String ref = declined.getStripeError() == null
                            || declined.getStripeError().getPaymentIntent() == null
                    ? null
                    : declined.getStripeError().getPaymentIntent().getId();
            if (AUTHENTICATION_REQUIRED.equals(declined.getCode())) {
                return new ChargeResult(ChargeResult.Outcome.ACTION_REQUIRED, ref, AUTHENTICATION_REQUIRED);
            }
            String code = declined.getDeclineCode() != null ? declined.getDeclineCode() : declined.getCode();
            return new ChargeResult(ChargeResult.Outcome.FAILED, ref, code);
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe could not take the charge: " + failed.getMessage(), failed);
        }
    }

    @Override
    public HostedSession startHostedPayment(HostedPaymentRequest request) {
        requireConfigured();
        try {
            Session session = client.v1()
                    .checkout()
                    .sessions()
                    .create(hostedPaymentParams(request), request.route().requestOptions(request.paymentId()));
            return new HostedSession(session.getId(), session.getUrl());
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe refused the payment session: " + failed.getMessage(), failed);
        }
    }

    @Override
    public ReaderInfo readReader(String readerRef, PaymentRoute route) {
        requireConfigured();
        try {
            Reader reader = client.v1().terminal().readers().retrieve(readerRef, route.requestOptions(null));
            if (Boolean.TRUE.equals(reader.getDeleted())) {
                throw new ProcessorException("Stripe has no reader " + readerRef + " on this account", null);
            }
            return new ReaderInfo(reader.getId(), reader.getLabel(), reader.getDeviceType());
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe could not read the reader: " + failed.getMessage(), failed);
        }
    }

    @Override
    public String startInPersonPayment(InPersonRequest request) {
        requireConfigured();
        PaymentIntent intent;
        try {
            intent = client.v1()
                    .paymentIntents()
                    .create(inPersonParams(request), request.route().requestOptions(request.paymentId()));
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe could not create the reader payment: " + failed.getMessage(), failed);
        }
        try {
            client.v1()
                    .terminal()
                    .readers()
                    .processPaymentIntent(
                            request.readerRef(),
                            ReaderProcessPaymentIntentParams.builder()
                                    .setPaymentIntent(intent.getId())
                                    .build(),
                            request.route().requestOptions(request.paymentId() + "-reader"));
            return intent.getId();
        } catch (StripeException failed) {
            // The reader may have the amount even though the call failed: cancel it, or keep it so its event confirms
            // it.
            if (withdrawn(request, intent.getId())) {
                throw new ProcessorException(
                        "Stripe could not send the payment to the reader: " + failed.getMessage(), failed);
            }
            log.warn(
                    "Reader payment {} for payment {} could not be confirmed as sent or cancelled; kept pending",
                    intent.getId(),
                    request.paymentId());
            return intent.getId();
        }
    }

    /** @return true when the payment intent is cancelled; false when it went through or Stripe could not say */
    private boolean withdrawn(InPersonRequest request, String intentId) {
        try {
            return cancelInPersonPayment(request.readerRef(), intentId, request.route());
        } catch (ProcessorException unreachable) {
            return false;
        }
    }

    @Override
    public boolean cancelInPersonPayment(String readerRef, String processorRef, PaymentRoute route) {
        requireConfigured();
        try {
            try {
                client.v1().terminal().readers().cancelAction(readerRef, route.requestOptions(null));
            } catch (StripeException readerIdle) {
                // The reader has nothing to cancel any more; the payment itself decides below.
            }
            PaymentIntent intent = client.v1().paymentIntents().retrieve(processorRef, route.requestOptions(null));
            if ("succeeded".equals(intent.getStatus()) || "processing".equals(intent.getStatus())) {
                return false;
            }
            if (!"canceled".equals(intent.getStatus())) {
                client.v1().paymentIntents().cancel(processorRef, route.requestOptions(null));
            }
            return true;
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe could not cancel the reader payment: " + failed.getMessage(), failed);
        }
    }

    @Override
    public RefundResult refund(RefundRequest request) {
        requireConfigured();
        try {
            com.stripe.model.Refund refund = client.v1()
                    .refunds()
                    .create(
                            RefundCreateParams.builder()
                                    .setPaymentIntent(request.paymentRef())
                                    .setAmount((long) request.amount())
                                    .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                                    .putMetadata("refundId", request.refundId())
                                    .putAllMetadata(request.route().metadata())
                                    .build(),
                            request.route().requestOptions(request.refundId()));
            String status = switch (refund.getStatus()) {
                case "succeeded" -> RefundResult.SUCCEEDED;
                case "failed", "canceled" -> RefundResult.FAILED;
                default -> RefundResult.PENDING;
            };
            return new RefundResult(refund.getId(), status);
        } catch (StripeException failed) {
            throw new ProcessorException("Stripe refused the refund: " + failed.getMessage(), failed);
        }
    }

    @Override
    public Optional<LedgerEvent> interpret(JsonNode event) {
        String account =
                event.path("account").isString() ? event.path("account").asString() : null;
        return StripeLedgerEvents.interpret(event, methodRef -> savedMethodKind(methodRef, account));
    }

    /** The saved method's own type, asked of Stripe on the connected account the event came from. */
    private String savedMethodKind(String methodRef, String account) {
        requireConfigured();
        try {
            RequestOptions options = account == null
                    ? RequestOptions.getDefault()
                    : RequestOptions.builder().setStripeAccount(account).build();
            PaymentMethod method = client.v1().paymentMethods().retrieve(methodRef, options);
            boolean wallet = method.getCard() != null && method.getCard().getWallet() != null;
            return StripeLedgerEvents.method(method.getType(), wallet);
        } catch (StripeException failed) {
            throw new ProcessorException(
                    "Stripe could not read the saved payment method: " + failed.getMessage(), failed);
        }
    }

    /** A direct, off-session charge of a saved method, confirmed at once, with the fee when the rate is set. */
    static PaymentIntentCreateParams offSessionParams(ChargeRequest request) {
        PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount((long) request.amount())
                .setCurrency(request.currency().toLowerCase(Locale.ROOT))
                .setCustomer(request.customerRef())
                .setPaymentMethod(request.methodRef())
                .addAllowedPaymentMethodType(intentMethodType(StripeLedgerEvents.processorMethod(request.method())))
                .setOffSession(true)
                .setConfirm(true)
                .setDescription(request.description())
                .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .putMetadata("paymentId", request.paymentId())
                .putMetadata("invoiceId", request.invoiceId())
                .putAllMetadata(request.route().metadata());
        if (request.route().takesFee()) {
            builder.setApplicationFeeAmount((long) request.route().applicationFeeCents());
        }
        return builder.build();
    }

    /** A card-present payment for a desk reader, captured at once, on the connected account with the fee. */
    static PaymentIntentCreateParams inPersonParams(InPersonRequest request) {
        PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount((long) request.amount())
                .setCurrency(request.currency().toLowerCase(Locale.ROOT))
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD_PRESENT)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.AUTOMATIC)
                .setDescription(request.description())
                .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .putMetadata("paymentId", request.paymentId())
                .putMetadata("invoiceId", request.invoiceId())
                .putAllMetadata(request.route().metadata());
        if (request.route().takesFee()) {
            builder.setApplicationFeeAmount((long) request.route().applicationFeeCents());
        }
        return builder.build();
    }

    /** Hosted Checkout in setup mode, offering only the location's methods. Wallets come with cards. */
    static SessionCreateParams setupParams(SetupRequest request) {
        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SETUP)
                .setCustomer(request.customerRef())
                .setCurrency(request.currency().toLowerCase(Locale.ROOT))
                .setSuccessUrl(request.successUrl())
                .setCancelUrl(request.cancelUrl())
                .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .putMetadata("payerId", request.payerId())
                .putAllMetadata(request.route().metadata())
                .setSetupIntentData(SessionCreateParams.SetupIntentData.builder()
                        .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                        .putMetadata("payerId", request.payerId())
                        .putAllMetadata(request.route().metadata())
                        .build());
        Set<String> types = new LinkedHashSet<>();
        for (String method : request.methods()) {
            types.add(StripeLedgerEvents.processorMethod(method));
        }
        for (String type : types) {
            builder.addAllowedPaymentMethodType(paymentMethodType(type));
        }
        return builder.build();
    }

    /** Hosted Checkout for one invoice, saving nothing new; the fee as on an off-session charge. */
    static SessionCreateParams hostedPaymentParams(HostedPaymentRequest request) {
        SessionCreateParams.PaymentIntentData.Builder intent = SessionCreateParams.PaymentIntentData.builder()
                .setDescription(request.description())
                .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .putMetadata("paymentId", request.paymentId())
                .putMetadata("invoiceId", request.invoiceId())
                .putMetadata(StripeLedgerEvents.HOSTED, "true")
                .putAllMetadata(request.route().metadata());
        if (request.route().takesFee()) {
            intent.setApplicationFeeAmount((long) request.route().applicationFeeCents());
        }
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setCustomer(request.customerRef())
                .setClientReferenceId(request.invoiceId())
                .setSuccessUrl(request.returnUrl())
                .setCancelUrl(request.returnUrl())
                .putMetadata(StripeMetadata.KIND, StripeMetadata.KIND_GYM_BILLING)
                .putMetadata("paymentId", request.paymentId())
                .putAllMetadata(request.route().metadata())
                // Card and wallets only: a delayed debit could fail after the page closes and leave it pending.
                .addAllowedPaymentMethodType(SessionCreateParams.AllowedPaymentMethodType.CARD)
                .setPaymentIntentData(intent.build())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(request.currency().toLowerCase(Locale.ROOT))
                                .setUnitAmount((long) request.amount())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(request.description())
                                        .build())
                                .build())
                        .build())
                .build();
    }

    private static SessionCreateParams.AllowedPaymentMethodType paymentMethodType(String stripeType) {
        return switch (stripeType) {
            case "sepa_debit" -> SessionCreateParams.AllowedPaymentMethodType.SEPA_DEBIT;
            case "bacs_debit" -> SessionCreateParams.AllowedPaymentMethodType.BACS_DEBIT;
            case "us_bank_account" -> SessionCreateParams.AllowedPaymentMethodType.US_BANK_ACCOUNT;
            default -> SessionCreateParams.AllowedPaymentMethodType.CARD;
        };
    }

    private static PaymentIntentCreateParams.AllowedPaymentMethodType intentMethodType(String stripeType) {
        return switch (stripeType) {
            case "sepa_debit" -> PaymentIntentCreateParams.AllowedPaymentMethodType.SEPA_DEBIT;
            case "bacs_debit" -> PaymentIntentCreateParams.AllowedPaymentMethodType.BACS_DEBIT;
            case "us_bank_account" -> PaymentIntentCreateParams.AllowedPaymentMethodType.US_BANK_ACCOUNT;
            default -> PaymentIntentCreateParams.AllowedPaymentMethodType.CARD;
        };
    }

    private static String lastError(PaymentIntent intent) {
        if (intent.getLastPaymentError() == null) {
            return null;
        }
        String decline = intent.getLastPaymentError().getDeclineCode();
        return decline != null ? decline : intent.getLastPaymentError().getCode();
    }

    private void requireConfigured() {
        if (!configured) {
            throw new ProcessorException("Stripe is not configured: STRIPE_SECRET_KEY is blank or a placeholder", null);
        }
    }
}
