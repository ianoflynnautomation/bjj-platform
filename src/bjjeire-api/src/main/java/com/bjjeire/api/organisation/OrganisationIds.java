package com.bjjeire.api.organisation;

/** Ids the start-up move uses so a second run finds the same documents. */
public final class OrganisationIds {
    /** The one {@link OrganisationSettings} document. */
    public static final String SETTINGS = "organisation";

    /**
     * The first location, created when the organisation has none. Seed data and the API tests use the same id, so a
     * seeded competition and a competition created in a test name the same gym.
     */
    public static final String BOOTSTRAP_LOCATION = "bbbbbbbbbbbbbbbbbbbbbbbb";

    private OrganisationIds() {}
}
