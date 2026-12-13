package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.web.FeatureResolution.Setting;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** ADR-0032: a feature is on only when it is entitled, the scope covers the location, and its needs are on. */
class FeatureResolutionTest {
    private static final Instant NOW = Instant.parse("2026-05-31T00:00:00Z");
    private static final String HERE = "bbbbbbbbbbbbbbbbbbbbbbbb";
    private static final String THERE = "cccccccccccccccccccccccc";

    private final Map<String, Setting> settings = new HashMap<>();
    private final Set<String> open = new HashSet<>();
    private final Set<String> entitled = new HashSet<>(FeatureCatalogue.storedWireNames());

    @BeforeEach
    void locations() {
        open.add(HERE);
        open.add(THERE);
    }

    @Test
    void shouldStayOffUntilTheOwnerSwitchesItOn() {
        assertThat(on(FeatureFlag.GYM, null)).isFalse();
        assertThat(on(FeatureFlag.GYM, HERE)).isFalse();
    }

    @Test
    void shouldBeOnEverywhereWhenTheScopeIsAllLocations() {
        settings.put("Gym", new Setting("allLocations", List.of(), null));

        assertThat(on(FeatureFlag.GYM, null)).isTrue();
        assertThat(on(FeatureFlag.GYM, HERE)).isTrue();
        assertThat(on(FeatureFlag.GYM, THERE)).isTrue();
    }

    @Test
    void shouldStayOffWhenThePlanDoesNotIncludeIt() {
        settings.put("Gym", new Setting("allLocations", List.of(), null));
        entitled.remove("Gym");

        assertThat(on(FeatureFlag.GYM, HERE)).isFalse();
    }

    @Test
    void shouldNotTreatAnEmptyLocationListAsEveryDependencyBeingOn() {
        settings.put("Booking", new Setting("allLocations", List.of(), null));
        open.clear();

        assertThat(on(FeatureFlag.BOOKING, null)).isFalse();
    }

    @Test
    void shouldAllowBookingEverywhereWhenThereAreNoLocationsAndGymIsOn() {
        settings.put("Gym", new Setting("allLocations", List.of(), null));
        settings.put("Booking", new Setting("allLocations", List.of(), null));
        open.clear();

        assertThat(on(FeatureFlag.BOOKING, null)).isTrue();
    }

    @Test
    void shouldBeOnOnlyAtLocationsWhereTheNeededFeatureIsOn() {
        settings.put("Gym", new Setting("chosenLocations", List.of(HERE), null));
        settings.put("Booking", new Setting("allLocations", List.of(), null));

        assertThat(on(FeatureFlag.BOOKING, HERE)).isTrue();
        assertThat(on(FeatureFlag.BOOKING, THERE)).isFalse();
        assertThat(on(FeatureFlag.BOOKING, null)).isTrue();
    }

    @Test
    void shouldNameTheTimetableWhenBookingIsAskedForEverywhere() {
        settings.put("Gym", new Setting("chosenLocations", List.of(HERE), null));

        assertThat(missing(FeatureFlag.BOOKING, "allLocations", List.of())).containsExactly("Timetable");
    }

    @Test
    void shouldTreatAnInsightsDependencyAsOnAnywhere() {
        settings.put("Billing", new Setting("chosenLocations", List.of(HERE), null));
        settings.put("RevenueForecasting", new Setting("allLocations", List.of(), null));

        assertThat(on(FeatureFlag.REVENUE_FORECASTING, null)).isTrue();
        assertThat(missing(FeatureFlag.REVENUE_FORECASTING, "allLocations", List.of()))
                .isEmpty();
    }

    @Test
    void shouldNameBillingWhenRevenueForecastingHasNoBilling() {
        assertThat(missing(FeatureFlag.REVENUE_FORECASTING, "allLocations", List.of()))
                .containsExactly("Billing");
    }

    @Test
    void shouldNeedAttendanceAtTheSameLocationForFacilityAccess() {
        settings.put("Attendance", new Setting("chosenLocations", List.of(HERE), null));
        settings.put("FacilityAccess", new Setting("chosenLocations", List.of(HERE, THERE), null));

        assertThat(on(FeatureFlag.FACILITY_ACCESS, HERE)).isTrue();
        assertThat(on(FeatureFlag.FACILITY_ACCESS, THERE)).isFalse();
    }

    @Test
    void shouldStayReadableDuringTheDowngradeWindowAndOffAfterIt() {
        entitled.remove("Dashboard");
        settings.put("Dashboard", new Setting("allLocations", List.of(), NOW.plusSeconds(60)));
        assertThat(on(FeatureFlag.DASHBOARD, HERE)).isTrue();
        assertThat(FeatureResolution.readOnly(
                        FeatureFlag.DASHBOARD, settings.get("Dashboard"), this::planIncludes, NOW))
                .isTrue();

        settings.put("Dashboard", new Setting("allLocations", List.of(), NOW.minusSeconds(1)));
        assertThat(on(FeatureFlag.DASHBOARD, HERE)).isFalse();
    }

    @Test
    void shouldIgnoreAChosenLocationThatIsClosed() {
        settings.put("Gym", new Setting("chosenLocations", List.of(HERE), null));
        open.remove(HERE);

        assertThat(on(FeatureFlag.GYM, HERE)).isFalse();
        assertThat(on(FeatureFlag.GYM, null)).isFalse();
    }

    private boolean on(FeatureFlag flag, String locationId) {
        return FeatureResolution.enabled(flag, locationId, settings, this::planIncludes, open, NOW);
    }

    private List<String> missing(FeatureFlag flag, String scope, List<String> locationIds) {
        return FeatureResolution.missing(flag, scope, locationIds, settings, this::planIncludes, open, NOW);
    }

    private boolean planIncludes(FeatureFlag flag) {
        return entitled.contains(flag.wireName());
    }
}
