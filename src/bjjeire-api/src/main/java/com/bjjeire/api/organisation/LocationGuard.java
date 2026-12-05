package com.bjjeire.api.organisation;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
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

    /** The location a competition or product is hosted at, and the zone and currency copied from it. */
    record HostingLocation(String id, ZoneId timeZone, String currency) {}
}
