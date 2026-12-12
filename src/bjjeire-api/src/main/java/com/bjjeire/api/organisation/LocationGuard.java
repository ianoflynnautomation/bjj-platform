package com.bjjeire.api.organisation;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.mongodb.core.query.Criteria;

/**
 * How other features read a location. A missing id is 404. A closed location cannot take a new competition or product.
 * A record that already belongs to a closed location may stay there.
 */
public interface LocationGuard {
    /** An open location a new competition or product may name. */
    HostingLocation requireOpen(String locationId);

    /**
     * The location a competition or product is saved with. {@code currentId} may be closed when it is the one the
     * record already has.
     */
    HostingLocation requireUsable(String locationId, String currentId);

    /** The zone dates at {@code locationId} are shown in. A missing location is read in {@code Europe/Dublin}. */
    ZoneId zoneOf(String locationId);

    /**
     * The date clause of the upcoming-competitions query. One shared today stays a plain {@code date} comparison, so a
     * page cached before midnight in that zone is not served after it.
     */
    Criteria upcomingCriteria(Instant now);

    /** Changes when any location crosses midnight, so the upcoming list is read again. */
    String todayKey(Instant now);

    /** Every stored location's zone, keyed by id. One read for a page of competitions. */
    Map<String, ZoneId> zones();

    /**
     * Refuses with 403 {@code reason} {@code location} when the signed-in staff member does not work at
     * {@code locationId} (spec 007 FR-004, #9102). An owner, an operator under support access, and a caller who is not
     * staff pass: the security configuration has already decided whether they may call the route at all.
     */
    void requireReach(String locationId);

    /**
     * The locations the signed-in staff member works at, for a list filter; empty when they reach every location. A
     * record with no location is in no scoped list.
     */
    Optional<Set<String>> reachable();

    /** Restricts {@code field} to {@link #reachable()}; null when there is nothing to restrict. */
    default Criteria reachableCriteria(String field) {
        return reachable().map(ids -> Criteria.where(field).in(ids)).orElse(null);
    }

    /** The location a competition or product is hosted at, and the zone and currency copied from it. */
    record HostingLocation(String id, ZoneId timeZone, String currency) {}
}
