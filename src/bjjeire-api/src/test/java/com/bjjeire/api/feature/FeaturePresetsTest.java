package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.web.FeatureCatalogue;
import com.bjjeire.api.web.FeatureResolution;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** #9201: Essentials keeps the simple gym, and a dry run is only the change list. */
class FeaturePresetsTest {
    @Test
    @Tag("#9201")
    void shouldPlanEssentialsAsTheSimpleGym() {
        FeaturePresets.Plan plan = FeaturePresets.plan("essentials", Map.of(), entitled());

        assertThat(plan.notEntitled()).isNull();
        assertThat(plan.unknownPreset()).isFalse();
        assertThat(plan.changes())
                .extracting(FeatureChange::feature)
                .containsExactlyInAnyOrder("Gym", "Attendance", "BeltTracking", "Dashboard");
        assertThat(plan.changes()).allMatch(change -> "allLocations".equals(change.scope()));
    }

    @Test
    @Tag("#9201")
    void shouldTurnOffAnythingEssentialsDoesNotKeep() {
        Map<String, FeatureResolution.Setting> current = new HashMap<>();
        current.put("Booking", new FeatureResolution.Setting("allLocations", List.of(), null));

        FeaturePresets.Plan plan = FeaturePresets.plan("essentials", current, entitled());

        assertThat(plan.changes())
                .anyMatch(change -> "Booking".equals(change.feature()) && "off".equals(change.scope()));
    }

    @Test
    @Tag("#9201")
    void shouldRefuseEssentialsWhenOneOfItsFeaturesIsNotInThePlan() {
        Set<String> entitled = entitled();
        entitled.remove("Gym");

        FeaturePresets.Plan plan = FeaturePresets.plan("essentials", Map.of(), entitled);

        assertThat(plan.notEntitled()).isEqualTo("Gym");
        assertThat(plan.changes()).isEmpty();
    }

    @Test
    void shouldLeaveAnUnentitledFeatureAloneOnComplete() {
        Set<String> entitled = entitled();
        entitled.remove("Booking");

        FeaturePresets.Plan plan = FeaturePresets.plan("complete", Map.of(), entitled);

        assertThat(plan.changes()).noneMatch(change -> "Booking".equals(change.feature()));
        assertThat(plan.changes()).anyMatch(change -> "Gym".equals(change.feature()));
    }

    @Test
    void shouldRejectAnUnknownPreset() {
        FeaturePresets.Plan plan = FeaturePresets.plan("pro", Map.of(), entitled());

        assertThat(plan.unknownPreset()).isTrue();
    }

    private static Set<String> entitled() {
        return new java.util.HashSet<>(FeatureCatalogue.storedWireNames());
    }
}
