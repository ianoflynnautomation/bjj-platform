package com.bjjeire.api.memberapp;

import java.util.List;

/**
 * The athlete's organisations other than the one this API serves. The index lives in the control plane (ADR-0023),
 * never in this tenant's database.
 */
public interface AthleteOrganisationIndex {
    /**
     * @param athleteId the athlete token's subject
     * @return organisations the control plane knows, or none when it is not configured
     */
    List<AthleteOrganisation> organisations(String athleteId);
}
