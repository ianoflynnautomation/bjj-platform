package com.bjjeire.api.feature;

import java.util.Optional;

/** How far an owner has switched a feature on. Stored as the wire value, which is the contract. */
public enum FeatureScope {
    OFF("off"),
    ALL_LOCATIONS("allLocations"),
    CHOSEN_LOCATIONS("chosenLocations");

    private final String wire;

    FeatureScope(String wire) {
        this.wire = wire;
    }

    /** @return {@code off}, {@code allLocations} or {@code chosenLocations} */
    public String wire() {
        return wire;
    }

    /**
     * @param wire scope from a request
     * @return the scope, or empty when it is not one of the three
     */
    public static Optional<FeatureScope> fromWire(String wire) {
        if (wire == null) {
            return Optional.empty();
        }
        for (FeatureScope scope : values()) {
            if (scope.wire.equals(wire)) {
                return Optional.of(scope);
            }
        }
        return Optional.empty();
    }
}
