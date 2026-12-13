package com.bjjeire.api.web;

import com.bjjeire.api.config.BjjEireProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Deployment flags for competitions and merch, and a 30-second cache of the organisation's switches (ADR-0032).
 *
 * <p>The cache stores the raw switches, not the resolved booleans, so a test that replaces the entitlement set is
 * visible on the next read. The writer of a switch calls {@link #evict()} itself; another instance hears
 * {@code FeatureSettingChanged} or waits for this TTL.
 */
@Service
public class FeatureFlagServiceImpl implements FeatureFlagService {
    /** How long one instance may keep a copy of the switches. */
    public static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final Map<FeatureFlag, Boolean> deployment;
    private final FeatureSettingSource settings;
    private final OrganisationEntitlements entitlements;
    private final OpenLocations locations;
    private final Clock clock;
    private volatile Snapshot cache;

    /**
     * Deployment flags only, with every organisation switch off. Unit tests that predate the switches use this.
     *
     * @param properties feature-flag map
     */
    public FeatureFlagServiceImpl(BjjEireProperties properties) {
        this(properties, () -> List.of(), OrganisationEntitlements.of(Set.of()), OpenLocations.NONE, Clock.systemUTC());
    }

    /**
     * The Spring constructor.
     *
     * @param properties deployment flags
     * @param settings stored switches
     * @param entitlements the plan
     * @param locations open locations
     * @param clock cache expiry
     */
    @Autowired
    public FeatureFlagServiceImpl(
            BjjEireProperties properties,
            FeatureSettingSource settings,
            OrganisationEntitlements entitlements,
            OpenLocations locations,
            Clock clock) {
        this.deployment = deploymentFlags(Objects.requireNonNull(properties, "properties"));
        this.settings = Objects.requireNonNull(settings, "settings");
        this.entitlements = Objects.requireNonNull(entitlements, "entitlements");
        this.locations = Objects.requireNonNull(locations, "locations");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public boolean isEnabled(FeatureFlag flag, FeatureFlagContext context) {
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(context, "context");
        if (!flag.organisationSwitch()) {
            return Boolean.TRUE.equals(deployment.get(flag));
        }
        Snapshot snapshot = current();
        return FeatureResolution.enabled(
                flag,
                context.locationId(),
                snapshot.settings(),
                entitlements::includes,
                snapshot.openIds(),
                clock.instant());
    }

    @Override
    public FeatureAccess access(FeatureFlag flag) {
        Objects.requireNonNull(flag, "flag");
        if (!flag.organisationSwitch()) {
            return Boolean.TRUE.equals(deployment.get(flag)) ? FeatureAccess.OPEN : FeatureAccess.ABSENT;
        }
        Snapshot snapshot = current();
        FeatureResolution.Setting setting =
                snapshot.settings().getOrDefault(flag.wireName(), FeatureResolution.Setting.off());
        boolean on = FeatureResolution.enabled(
                flag, null, snapshot.settings(), entitlements::includes, snapshot.openIds(), clock.instant());
        if (!on) {
            return FeatureAccess.ABSENT;
        }
        if (FeatureResolution.readOnly(flag, setting, entitlements::includes, clock.instant())) {
            return FeatureAccess.READ_ONLY;
        }
        return FeatureAccess.OPEN;
    }

    @Override
    public Map<String, Boolean> frontendFlags() {
        Map<String, Boolean> flags = new LinkedHashMap<>();
        for (FeatureFlag flag : FeatureFlag.values()) {
            flags.put(flag.wireName(), isEnabled(flag, FeatureFlagContext.anonymous()));
        }
        return Collections.unmodifiableMap(flags);
    }

    @Override
    public Map<String, Map<String, Boolean>> locations() {
        Snapshot snapshot = current();
        Map<String, Map<String, Boolean>> byLocation = new LinkedHashMap<>();
        for (String id : snapshot.openIds()) {
            byLocation.put(id, flagsAt(snapshot, id));
        }
        return Collections.unmodifiableMap(byLocation);
    }

    @Override
    public void evict() {
        cache = null;
    }

    private Map<String, Boolean> flagsAt(Snapshot snapshot, String locationId) {
        Map<String, Boolean> flags = new LinkedHashMap<>();
        for (FeatureFlag flag : FeatureFlag.values()) {
            if (flag.organisationSwitch()) {
                flags.put(
                        flag.wireName(),
                        FeatureResolution.enabled(
                                flag,
                                locationId,
                                snapshot.settings(),
                                entitlements::includes,
                                snapshot.openIds(),
                                clock.instant()));
            }
        }
        return Collections.unmodifiableMap(flags);
    }

    private Snapshot current() {
        Snapshot snapshot = cache;
        if (fresh(snapshot)) {
            return snapshot;
        }
        synchronized (this) {
            return loadIfStale();
        }
    }

    private Snapshot loadIfStale() {
        Snapshot snapshot = cache;
        if (fresh(snapshot)) {
            return snapshot;
        }
        Map<String, FeatureResolution.Setting> stored = new HashMap<>();
        for (FeatureSettingSnapshot row : settings.load()) {
            stored.put(
                    row.feature(), new FeatureResolution.Setting(row.scope(), row.locationIds(), row.readOnlyUntil()));
        }
        Set<String> openIds = new LinkedHashSet<>(locations.ids());
        snapshot = new Snapshot(
                Map.copyOf(stored), Set.copyOf(openIds), clock.instant().plus(CACHE_TTL));
        cache = snapshot;
        return snapshot;
    }

    private boolean fresh(Snapshot snapshot) {
        return snapshot != null && clock.instant().isBefore(snapshot.expiresAt());
    }

    private static Map<FeatureFlag, Boolean> deploymentFlags(BjjEireProperties properties) {
        Map<String, Boolean> configured = properties.featureFlags();
        EnumMap<FeatureFlag, Boolean> snapshot = new EnumMap<>(FeatureFlag.class);
        snapshot.put(FeatureFlag.COMPETITIONS, match(configured, FeatureFlag.COMPETITIONS.wireName()));
        snapshot.put(FeatureFlag.MERCH, match(configured, FeatureFlag.MERCH.wireName()));
        return Map.copyOf(snapshot);
    }

    private static boolean match(Map<String, Boolean> configured, String wireName) {
        if (configured == null) {
            return false;
        }
        Boolean exactMatch = configured.get(wireName);
        if (exactMatch != null) {
            return exactMatch;
        }
        String normalizedName = normalize(wireName);
        for (Map.Entry<String, Boolean> entry : configured.entrySet()) {
            Boolean value = entry.getValue();
            if (value != null && normalize(entry.getKey()).equals(normalizedName)) {
                return value;
            }
        }
        return false;
    }

    private static String normalize(String name) {
        return name.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT);
    }

    private record Snapshot(Map<String, FeatureResolution.Setting> settings, Set<String> openIds, Instant expiresAt) {}
}
