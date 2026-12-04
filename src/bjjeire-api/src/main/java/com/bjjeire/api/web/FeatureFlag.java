package com.bjjeire.api.web;

/**
 * Catalogue flags served to the SPA.
 *
 * <p>The wire name is the JSON key of {@code GET /api/v1/featureflag}. Renaming one is a breaking API change. Removing
 * one is a delete here and in the SPA catalogue.
 */
public enum FeatureFlag {
    /** In-house competitions, accounts and sign-ups. Off unless an environment enables it (ADR-0013). */
    BJJEIRE_COMPETITIONS("BjjEireCompetitions"),
    /** BJJ Éire merch: products, basket, guest checkout and the organiser's shop admin. Off by default (ADR-0016). */
    MERCH("Merch");

    private final String wireName;

    FeatureFlag(String wireName) {
        this.wireName = wireName;
    }

    /**
     * Returns the PascalCase contract name.
     *
     * @return JSON key
     */
    public String wireName() {
        return wireName;
    }
}
