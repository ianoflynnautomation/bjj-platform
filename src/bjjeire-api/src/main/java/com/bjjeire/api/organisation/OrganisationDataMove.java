package com.bjjeire.api.organisation;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionRules;
import com.bjjeire.api.competition.Division;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.BootstrapProperties;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.registration.CompetitionRegistration;
import java.time.ZoneId;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Creates the organisation and its first location, then stamps that location on every record that has none (spec 007
 * slice 4, research R8). A second run changes nothing. The first owner is invited by {@code staff.StaffBootstrap}.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@Order(2)
public class OrganisationDataMove implements ApplicationRunner {
    private static final String FALLBACK_NAME = "BJJ Éire";
    private static final String FALLBACK_COUNTRY = "IE";
    private static final String FALLBACK_CURRENCY = "EUR";

    private static final List<String> STAMPED = List.of(
            Competition.ENTITY_NAME, CompetitionRegistration.ENTITY_NAME, Product.ENTITY_NAME, MerchOrder.ENTITY_NAME);

    private final MongoTemplate mongoTemplate;
    private final BjjEireProperties properties;
    private final BootstrapProperties bootstrap;

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("validate") || args.containsOption("help")) {
            log.info("Skipping organisation data move — no-database mode requested");
            return;
        }
        move();
    }

    /**
     * Creates the settings and the first location when they are absent, then stamps {@code locationId}. Returns true
     * when this run wrote something.
     */
    public boolean move() {
        Counts before = counts();
        boolean settingsExisted = settings() != null;
        boolean locationExisted = mongoTemplate.exists(new Query(), OrganisationLocation.class);
        ensureSettings();
        String locationId = ensureLocation();
        long stamped = stamp(locationId);
        Counts after = counts();
        log.info(
                "Organisation data move counts before {} and after {} (competitions, divisions, sign-ups, results,"
                        + " accounts, products, orders)",
                before,
                after);
        if (settingsExisted && locationExisted && stamped == 0) {
            log.info("nothing to move");
            return false;
        }
        if (!settingsExisted) {
            log.info("First owner invitation waits for the staff slice");
        }
        log.info("Organisation data move stamped {} document(s) with location {}", stamped, locationId);
        return true;
    }

    /** Restores the settings and the bootstrap location after a test wipe. Does not stamp existing records. */
    public void ensureBootstrap() {
        ensureSettings();
        if (!mongoTemplate.exists(new Query(), OrganisationLocation.class)) {
            insertLocation(OrganisationIds.BOOTSTRAP_LOCATION);
        }
    }

    private void ensureSettings() {
        if (settings() != null) {
            return;
        }
        BjjEireProperties.Organisation organisation = properties.organisation();
        OrganisationSettings settings = OrganisationSettings.builder()
                .id(OrganisationIds.SETTINGS)
                .slug(organisation.slug())
                .name(organisation.name().isBlank() ? FALLBACK_NAME : organisation.name())
                .contactEmail(organisation.contactEmail())
                .paymentMode(PaymentMode.CENTRAL)
                .version(0L)
                .build();
        try {
            mongoTemplate.insert(settings);
        } catch (DuplicateKeyException alreadyThere) {
            log.info("Organisation settings were created by another copy");
        }
    }

    private String ensureLocation() {
        OrganisationLocation bootstrap =
                mongoTemplate.findById(OrganisationIds.BOOTSTRAP_LOCATION, OrganisationLocation.class);
        if (bootstrap != null) {
            return bootstrap.getId();
        }
        OrganisationLocation first = mongoTemplate.findOne(
                new Query().with(Sort.by(Sort.Direction.ASC, "_id")).limit(1), OrganisationLocation.class);
        if (first != null) {
            return first.getId();
        }
        return insertLocation(OrganisationIds.BOOTSTRAP_LOCATION).getId();
    }

    private OrganisationLocation insertLocation(String id) {
        BootstrapProperties.Location configured = bootstrap.location();
        String name = blank(configured.name())
                ? (properties.organisation().name().isBlank()
                        ? FALLBACK_NAME
                        : properties.organisation().name())
                : configured.name().trim();
        String country = blank(configured.country())
                ? FALLBACK_COUNTRY
                : configured.country().trim().toUpperCase(Locale.ROOT);
        String timeZone = blank(configured.timeZone())
                ? CompetitionRules.ZONE.getId()
                : configured.timeZone().trim();
        String currency = blank(configured.currency())
                ? FALLBACK_CURRENCY
                : configured.currency().trim().toUpperCase(Locale.ROOT);
        requireZone(timeZone);
        requireCurrency(currency);
        OrganisationLocation location = OrganisationLocation.builder()
                .id(id)
                .name(name)
                .address(new LocationAddress(
                        text(configured.street()),
                        text(configured.postcode()),
                        text(configured.city()),
                        blank(configured.region()) ? null : configured.region().trim(),
                        country))
                .timeZone(timeZone)
                .currency(currency)
                .state(LocationState.OPEN)
                .version(0L)
                .build();
        try {
            return mongoTemplate.insert(location);
        } catch (DuplicateKeyException alreadyThere) {
            OrganisationLocation existing = mongoTemplate.findById(id, OrganisationLocation.class);
            if (existing != null) {
                return existing;
            }
            throw alreadyThere;
        }
    }

    private long stamp(String locationId) {
        long stamped = 0;
        for (String collection : STAMPED) {
            Criteria missing = new Criteria()
                    .orOperator(
                            Criteria.where("locationId").is(null),
                            Criteria.where("locationId").exists(false));
            stamped += mongoTemplate
                    .updateMulti(Query.query(missing), Update.update("locationId", locationId), collection)
                    .getModifiedCount();
        }
        return stamped;
    }

    private Counts counts() {
        DivisionCounts divisions = divisionsAndResults();
        return new Counts(
                mongoTemplate.count(new Query(), Competition.class),
                divisions.divisions(),
                mongoTemplate.count(new Query(), CompetitionRegistration.class),
                divisions.results(),
                mongoTemplate.count(new Query(), Account.class),
                mongoTemplate.count(new Query(), Product.class),
                mongoTemplate.count(new Query(), MerchOrder.class));
    }

    private DivisionCounts divisionsAndResults() {
        long divisions = 0;
        long results = 0;
        Query query = new Query();
        query.fields().include("divisions");
        for (Competition competition : mongoTemplate.find(query, Competition.class)) {
            List<Division> divisionList = competition.getDivisions() == null ? List.of() : competition.getDivisions();
            divisions += divisionList.size();
            for (Division division : divisionList) {
                if (division.getResult() != null) {
                    results++;
                }
            }
        }
        return new DivisionCounts(divisions, results);
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }

    private static void requireZone(String timeZone) {
        if (!ZoneId.getAvailableZoneIds().contains(timeZone)) {
            throw new IllegalStateException(
                    "bjj-platform.bootstrap.location.time-zone is not an IANA time zone: " + timeZone);
        }
    }

    private static void requireCurrency(String currency) {
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException rejected) {
            throw new IllegalStateException(
                    "bjj-platform.bootstrap.location.currency is not an ISO 4217 code: " + currency, rejected);
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    /** The counts the move must leave unchanged. */
    record Counts(
            long competitions, long divisions, long signUps, long results, long accounts, long products, long orders) {}

    private record DivisionCounts(long divisions, long results) {}
}
