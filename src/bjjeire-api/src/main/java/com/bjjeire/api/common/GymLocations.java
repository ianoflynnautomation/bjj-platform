package com.bjjeire.api.common;

import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Locations where Gym is on and the signed-in staff member may work. */
@Component
public class GymLocations {
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;

    /**
     * Wires the catalogue and the reach check.
     *
     * @param featureFlags catalogue
     * @param locationGuard who can reach a location
     */
    public GymLocations(FeatureFlagService featureFlags, LocationGuard locationGuard) {
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
    }

    /** Location ids the caller may list. Empty when Gym is on nowhere they work. */
    public Set<String> openToStaff() {
        Set<String> gymOn = new HashSet<>();
        featureFlags.locations().forEach((locationId, flags) -> {
            if (Boolean.TRUE.equals(flags.get(FeatureFlag.GYM.wireName()))) {
                gymOn.add(locationId);
            }
        });
        locationGuard.reachable().ifPresent(gymOn::retainAll);
        return gymOn;
    }
}
