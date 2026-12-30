package com.bjjeire.api.organisation;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.PaymentsProperties;
import com.bjjeire.api.organisation.PaymentDtos.OnboardingCommand;
import com.bjjeire.api.organisation.PaymentDtos.OnboardingLinkDto;
import com.bjjeire.api.organisation.PaymentDtos.PayeeDto;
import com.bjjeire.api.organisation.PaymentDtos.PaymentSettingsDto;
import com.bjjeire.api.organisation.PaymentDtos.SwitchPaymentModeCommand;
import com.bjjeire.api.organisation.StripeConnectGateway.ConnectGatewayException;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Mongo and Stripe Connect implementation of {@link PaymentSettingsService}. An account id becomes a payee's
 * {@code stripeAccountId} only once Stripe reports charges enabled; until then it is the payee's
 * {@code pendingStripeAccountId} and nothing is paid to it (#9120).
 */
@Slf4j
@Service
public class PaymentSettingsServiceImpl implements PaymentSettingsService {
    private static final String DEFAULT_COUNTRY = "IE";
    private static final String STRIPE_ACCOUNT_ID = "stripeAccountId";
    private static final String PENDING_STRIPE_ACCOUNT_ID = "pendingStripeAccountId";
    private static final String STRIPE_ACCOUNT_REQUEST_KEY = "stripeAccountRequestKey";

    private final MongoTemplate mongoTemplate;
    private final StripeConnectGateway connectGateway;
    private final AuditRecorder auditRecorder;
    private final int feeBasisPoints;
    private final String siteUrl;

    public PaymentSettingsServiceImpl(
            MongoTemplate mongoTemplate,
            StripeConnectGateway connectGateway,
            AuditRecorder auditRecorder,
            PaymentsProperties payments,
            BjjEireProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.connectGateway = connectGateway;
        this.auditRecorder = auditRecorder;
        this.feeBasisPoints = payments.feeBasisPoints();
        this.siteUrl = properties.publicSiteUrl();
    }

    @Override
    public Optional<PaymentSettingsDto> get() {
        OrganisationSettings settings = settings();
        if (settings == null) {
            return Optional.empty();
        }
        if (settings.getPendingStripeAccountId() != null) {
            refresh(settings.getPendingStripeAccountId());
        }
        for (OrganisationLocation location : mongoTemplate.find(
                Query.query(Criteria.where(PENDING_STRIPE_ACCOUNT_ID).ne(null)), OrganisationLocation.class)) {
            refresh(location.getPendingStripeAccountId());
        }
        return Optional.of(toDto(settings()));
    }

    @Override
    public OnboardingLinkDto startOnboarding(OnboardingCommand command) {
        OrganisationSettings settings = settings();
        if (settings == null) {
            throw ApiProblems.notFound();
        }
        String locationId = command == null ? null : command.locationId();
        OrganisationLocation location = null;
        if (locationId != null) {
            location = mongoTemplate.findById(locationId, OrganisationLocation.class);
            if (location == null) {
                throw ApiProblems.notFound();
            }
        }
        String connected = location == null ? settings.getStripeAccountId() : location.getStripeAccountId();
        if (connected != null) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "This payment account is already connected. Manage it in Stripe.");
        }
        String pending = location == null ? settings.getPendingStripeAccountId() : location.getPendingStripeAccountId();
        String returnPage = siteUrl + "/admin/payments";
        try {
            if (pending == null) {
                // One key per payee: two clicks, or a retry after a lost answer, create one account.
                String key = requestKey(settings, location);
                pending = createAccount(settings, location, key);
                Update update = new Update().set(PENDING_STRIPE_ACCOUNT_ID, pending);
                if (location == null) {
                    mongoTemplate.updateFirst(byId(OrganisationIds.SETTINGS), update, OrganisationSettings.class);
                    auditRecorder.record(AuditAction.Update, OrganisationSettings.ENTITY_NAME, settings.getId(), 1);
                } else {
                    mongoTemplate.updateFirst(byId(location.getId()), update, OrganisationLocation.class);
                    auditRecorder.record(AuditAction.Update, OrganisationLocation.ENTITY_NAME, location.getId(), 1);
                }
            }
            String url = connectGateway.onboardingLink(
                    pending, returnPage + "?payments=refresh", returnPage + "?payments=return");
            return new OnboardingLinkDto(url);
        } catch (ConnectGatewayException failed) {
            log.error("Stripe onboarding could not be started: {}", failed.getMessage());
            if (failed.refused()) {
                throw ApiProblems.badGateway(
                        ProblemTypes.PAYMENT_SETUP_REFUSED,
                        "Stripe refused the request, so the account is not connected. The platform's Stripe setup needs"
                                + " attention before you can connect it.");
            }
            throw ApiProblems.badGateway(
                    ProblemTypes.PAYMENT_UNAVAILABLE, "Stripe could not be reached. Nothing was changed; try again.");
        }
    }

    @Override
    public Optional<PaymentSettingsDto> switchMode(SwitchPaymentModeCommand command) {
        if (!Boolean.TRUE.equals(command.confirm())) {
            throw ApiProblems.validation(
                    "Confirm", "Confirm that new sales go to the other payment accounts.", "CONFIRMATION_REQUIRED");
        }
        OrganisationSettings existing = settings();
        if (existing == null) {
            return Optional.empty();
        }
        // Payments already taken keep the account stored on them (FR-017): only new sales follow the mode.
        OrganisationSettings saved = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(OrganisationIds.SETTINGS)
                        .and("version")
                        .is(command.version())),
                new Update().set("paymentMode", command.mode()).inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                OrganisationSettings.class);
        if (saved == null) {
            throw new OptimisticLockingFailureException("This organisation was changed. Reload it and try again.");
        }
        auditRecorder.record(AuditAction.Update, OrganisationSettings.ENTITY_NAME, saved.getId(), 1);
        log.info("Payment mode switched to {}", command.mode());
        return Optional.of(toDto(saved));
    }

    @Override
    public void onAccountUpdated(String accountId, boolean chargesEnabled) {
        if (chargesEnabled) {
            promote(accountId);
        }
    }

    @Override
    public boolean isKnownAccount(String accountId) {
        if (accountId == null) {
            return false;
        }
        Criteria either = new Criteria()
                .orOperator(
                        Criteria.where(STRIPE_ACCOUNT_ID).is(accountId),
                        Criteria.where(PENDING_STRIPE_ACCOUNT_ID).is(accountId));
        return mongoTemplate.exists(Query.query(either), OrganisationSettings.class)
                || mongoTemplate.exists(Query.query(either), OrganisationLocation.class);
    }

    /** Asks Stripe about a pending account; connects it once it can charge. A failure to ask leaves it pending. */
    private void refresh(String pendingAccountId) {
        try {
            if (connectGateway.chargesEnabled(pendingAccountId)) {
                promote(pendingAccountId);
            }
        } catch (ConnectGatewayException unknown) {
            log.warn("Could not ask Stripe about account {}: {}", pendingAccountId, unknown.getMessage());
        }
    }

    /** Moves a pending account to the payee's connected account, once; a second call finds nothing pending. */
    private void promote(String accountId) {
        Query pending = Query.query(Criteria.where(PENDING_STRIPE_ACCOUNT_ID).is(accountId));
        Update connect = new Update().set(STRIPE_ACCOUNT_ID, accountId).unset(PENDING_STRIPE_ACCOUNT_ID);
        OrganisationSettings settings = mongoTemplate.findAndModify(pending, connect, OrganisationSettings.class);
        if (settings != null) {
            auditRecorder.record(AuditAction.Update, OrganisationSettings.ENTITY_NAME, settings.getId(), 1);
            log.info("Central payment account {} connected", accountId);
        }
        OrganisationLocation location = mongoTemplate.findAndModify(pending, connect, OrganisationLocation.class);
        if (location != null) {
            auditRecorder.record(AuditAction.Update, OrganisationLocation.ENTITY_NAME, location.getId(), 1);
            log.info("Payment account {} connected for location {}", accountId, location.getId());
        }
    }

    private PaymentSettingsDto toDto(OrganisationSettings settings) {
        PaymentMode mode = settings.getPaymentMode() == null ? PaymentMode.CENTRAL : settings.getPaymentMode();
        PayeeDto central = new PayeeDto(
                null,
                settings.getName(),
                state(settings.getStripeAccountId(), settings.getPendingStripeAccountId()),
                settings.getStripeAccountId(),
                null,
                false);
        List<PayeeDto> locations =
                mongoTemplate
                        .find(new Query().with(Sort.by(Sort.Direction.ASC, "name")), OrganisationLocation.class)
                        .stream()
                        .sorted(Comparator.comparing(location -> location.getState() == LocationState.CLOSED))
                        .map(location -> {
                            PayeeState state =
                                    state(location.getStripeAccountId(), location.getPendingStripeAccountId());
                            boolean blocked = mode == PaymentMode.PER_LOCATION
                                    && location.getState() != LocationState.CLOSED
                                    && state != PayeeState.CONNECTED;
                            return new PayeeDto(
                                    location.getId(),
                                    location.getName(),
                                    state,
                                    location.getStripeAccountId(),
                                    location.getState(),
                                    blocked);
                        })
                        .toList();
        return new PaymentSettingsDto(mode, feeBasisPoints, central, locations, settings.getVersion());
    }

    private static PayeeState state(String connected, String pending) {
        if (connected != null) {
            return PayeeState.CONNECTED;
        }
        return pending != null ? PayeeState.PENDING : PayeeState.NOT_CONNECTED;
    }

    /** The payee's country: the location's, or for the central account the first open location's. */
    private String countryOf(OrganisationLocation location) {
        OrganisationLocation source = location;
        if (source == null) {
            source = mongoTemplate.findOne(
                    Query.query(Criteria.where("state").is(LocationState.OPEN))
                            .with(Sort.by(Sort.Direction.ASC, "name"))
                            .limit(1),
                    OrganisationLocation.class);
        }
        if (source == null || source.getAddress() == null || source.getAddress().country() == null) {
            return DEFAULT_COUNTRY;
        }
        return source.getAddress().country();
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }

    /**
     * Creates the payee's account. Stripe replays a refusal for its key, so a refused key is dropped for the next try.
     */
    private String createAccount(OrganisationSettings settings, OrganisationLocation location, String key) {
        try {
            return connectGateway.createAccount(countryOf(location), settings.getContactEmail(), key);
        } catch (ConnectGatewayException failed) {
            if (failed.refused()) {
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id")
                                .is(location == null ? OrganisationIds.SETTINGS : location.getId())
                                .and(STRIPE_ACCOUNT_REQUEST_KEY)
                                .is(key)),
                        new Update().unset(STRIPE_ACCOUNT_REQUEST_KEY),
                        location == null ? OrganisationSettings.class : OrganisationLocation.class);
            }
            throw failed;
        }
    }

    /**
     * The payee's idempotency key for creating its Stripe account, stored once: the first caller's nonce wins, so two
     * concurrent clicks use one key, and no other organisation or environment ever uses it.
     */
    private String requestKey(OrganisationSettings settings, OrganisationLocation location) {
        String id = location == null ? OrganisationIds.SETTINGS : location.getId();
        Class<?> type = location == null ? OrganisationSettings.class : OrganisationLocation.class;
        String candidate = "connect-account-" + settings.getSlug() + "-" + (location == null ? "organisation" : id)
                + "-" + UUID.randomUUID();
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id")
                        .is(id)
                        .and(STRIPE_ACCOUNT_REQUEST_KEY)
                        .exists(false)),
                new Update().set(STRIPE_ACCOUNT_REQUEST_KEY, candidate),
                type);
        if (location == null) {
            OrganisationSettings stored = mongoTemplate.findById(id, OrganisationSettings.class);
            return stored == null ? candidate : stored.getStripeAccountRequestKey();
        }
        OrganisationLocation stored = mongoTemplate.findById(id, OrganisationLocation.class);
        return stored == null ? candidate : stored.getStripeAccountRequestKey();
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("_id").is(id));
    }
}
