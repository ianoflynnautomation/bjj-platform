package com.bjjeire.api.testsupport;

import com.bjjeire.api.memberapp.AthleteOrganisation;
import com.bjjeire.api.memberapp.AthleteOrganisationIndex;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The athlete–organisation index for tests. Production reads the control plane and stores nothing in this tenant's
 * database (ADR-0023).
 */
public class RecordingAthleteOrganisationIndex implements AthleteOrganisationIndex {
    private final ConcurrentHashMap<String, List<AthleteOrganisation>> byAthlete = new ConcurrentHashMap<>();

    /** @param athleteId the token subject @param organisations the other organisations that athlete can open */
    public void set(String athleteId, List<AthleteOrganisation> organisations) {
        byAthlete.put(athleteId, List.copyOf(organisations));
    }

    @Override
    public List<AthleteOrganisation> organisations(String athleteId) {
        return byAthlete.getOrDefault(athleteId, List.of());
    }

    public void reset() {
        byAthlete.clear();
    }
}
