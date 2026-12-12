package com.bjjeire.api.organisation;

import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.competition.CompetitionRules;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

/** Reads {@link OrganisationLocation} for the features that belong to a gym. */
@Service
@RequiredArgsConstructor
public class LocationGuardImpl implements LocationGuard {
    private final MongoTemplate mongoTemplate;

    @Override
    public HostingLocation requireOpen(String locationId) {
        OrganisationLocation location = find(locationId);
        if (location == null) {
            throw ApiProblems.notFound();
        }
        if (location.getState() == LocationState.CLOSED) {
            throw ApiProblems.conflict(
                    ProblemTypes.LOCATION_CLOSED, "This location is closed. Choose an open location.");
        }
        return hosting(location);
    }

    @Override
    public HostingLocation requireUsable(String locationId, String currentId) {
        if (locationId != null && locationId.equals(currentId)) {
            OrganisationLocation location = find(locationId);
            if (location == null) {
                throw ApiProblems.notFound();
            }
            return hosting(location);
        }
        return requireOpen(locationId);
    }

    @Override
    public ZoneId zoneOf(String locationId) {
        OrganisationLocation location = locationId == null ? null : find(locationId);
        if (location == null || location.getTimeZone() == null) {
            return CompetitionRules.ZONE;
        }
        return ZoneId.of(location.getTimeZone());
    }

    @Override
    public Criteria upcomingCriteria(Instant now) {
        LocalDate dublinToday = now.atZone(CompetitionRules.ZONE).toLocalDate();
        Map<LocalDate, List<String>> byToday = new LinkedHashMap<>();
        for (OrganisationLocation location : mongoTemplate.findAll(OrganisationLocation.class)) {
            if (location.getTimeZone() == null) {
                continue;
            }
            LocalDate today = now.atZone(ZoneId.of(location.getTimeZone())).toLocalDate();
            byToday.computeIfAbsent(today, ignored -> new ArrayList<>()).add(location.getId());
        }
        boolean oneToday = byToday.keySet().stream().allMatch(dublinToday::equals);
        if (oneToday) {
            return Criteria.where("date").gte(dublinToday);
        }
        List<Criteria> parts = new ArrayList<>();
        parts.add(new Criteria()
                .andOperator(
                        new Criteria()
                                .orOperator(
                                        Criteria.where("locationId").is(null),
                                        Criteria.where("locationId").exists(false)),
                        Criteria.where("date").gte(dublinToday)));
        for (Map.Entry<LocalDate, List<String>> entry : byToday.entrySet()) {
            parts.add(new Criteria()
                    .andOperator(
                            Criteria.where("locationId").in(entry.getValue()),
                            Criteria.where("date").gte(entry.getKey())));
        }
        return new Criteria().orOperator(parts.toArray(Criteria[]::new));
    }

    @Override
    public String todayKey(Instant now) {
        StringBuilder key = new StringBuilder();
        key.append(CompetitionRules.ZONE.getId())
                .append('=')
                .append(now.atZone(CompetitionRules.ZONE).toLocalDate());
        for (OrganisationLocation location : mongoTemplate.findAll(OrganisationLocation.class)) {
            if (location.getTimeZone() == null) {
                continue;
            }
            ZoneId zone = ZoneId.of(location.getTimeZone());
            key.append('|')
                    .append(zone.getId())
                    .append('=')
                    .append(now.atZone(zone).toLocalDate());
        }
        return key.toString();
    }

    @Override
    public Map<String, ZoneId> zones() {
        Map<String, ZoneId> zones = new HashMap<>();
        for (OrganisationLocation location : mongoTemplate.findAll(OrganisationLocation.class)) {
            if (location.getId() == null || location.getTimeZone() == null) {
                continue;
            }
            zones.put(location.getId(), ZoneId.of(location.getTimeZone()));
        }
        return zones;
    }

    @Override
    public void requireReach(String locationId) {
        Optional<StaffAccess> access = StaffAccess.current();
        if (access.isPresent() && !access.get().canReach(locationId)) {
            throw ApiProblems.forbiddenLocation();
        }
    }

    @Override
    public Optional<Set<String>> reachable() {
        return StaffAccess.current().filter(access -> !access.everyLocation()).map(StaffAccess::locationIds);
    }

    private OrganisationLocation find(String locationId) {
        return locationId == null ? null : mongoTemplate.findById(locationId, OrganisationLocation.class);
    }

    private static HostingLocation hosting(OrganisationLocation location) {
        return new HostingLocation(location.getId(), ZoneId.of(location.getTimeZone()), location.getCurrency());
    }
}
