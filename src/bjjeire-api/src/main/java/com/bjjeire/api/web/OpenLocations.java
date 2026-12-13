package com.bjjeire.api.web;

import java.util.List;

/** The organisation's open locations. The organisation package implements it. */
public interface OpenLocations {
    /** No locations. Unit tests that do not care about a location use this. */
    OpenLocations NONE = new OpenLocations() {
        @Override
        public List<String> ids() {
            return List.of();
        }

        @Override
        public boolean isOpen(String id) {
            return false;
        }
    };

    /**
     * Returns the ids of locations that are open.
     *
     * @return open location ids
     */
    List<String> ids();

    /**
     * Tells whether a location exists and is open.
     *
     * @param id location id
     * @return true when that location is open
     */
    boolean isOpen(String id);
}
