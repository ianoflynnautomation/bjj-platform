package com.bjjeire.api.competition;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.LocationGuard.HostingLocation;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.ComparisonOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** Mongo implementation of {@link CompetitionService}. */
@Service
@RequiredArgsConstructor
public class CompetitionServiceImpl implements CompetitionService {
    private static final Set<CompetitionStatus> EDITABLE = Set.of(CompetitionStatus.DRAFT, CompetitionStatus.PUBLISHED);

    private final MongoTemplate mongoTemplate;
    private final AuditInfoProvider auditInfoProvider;
    private final AuditRecorder auditRecorder;
    private final ApiCache cache;
    private final UriService uriService;
    private final Clock clock;
    private final DivisionSignUps divisionSignUps;
    private final LocationGuard locationGuard;

    @Override
    public PagedResponse<CompetitionSummaryDto> getUpcoming(PaginationRequest paginationRequest, String basePath) {
        // The date in each location is part of the key, so a page cached yesterday is never served after midnight.
        Instant now = clock.instant();
        String key = "Competitions_Upcoming_%s_Page%d_PageSize%d"
                .formatted(locationGuard.todayKey(now), paginationRequest.page(), paginationRequest.pageSize());
        PagedResponse<CompetitionSummaryDto> cached = cache.getOrCreate(
                ApiCache.COMPETITIONS_TAG,
                key,
                () -> loadPage(
                        paginationRequest, upcoming(now), Sort.by(Sort.Order.asc("date"), Sort.Order.asc("name"))));
        return PagedResponses.withNavigationLinks(atNow(cached), uriService, basePath);
    }

    /**
     * Published, and the competition day has not passed in its location. One shared today stays a plain {@code date}
     * comparison, which is what a cache check asserts.
     */
    private Criteria upcoming(Instant now) {
        Criteria dates = locationGuard.upcomingCriteria(now);
        org.bson.Document clause = dates.getCriteriaObject();
        Object date = clause.get("date");
        if (clause.size() == 1 && date instanceof org.bson.Document comparison && comparison.get("$gte") != null) {
            return Criteria.where("status")
                    .is(CompetitionStatus.PUBLISHED)
                    .and("date")
                    .gte(comparison.get("$gte"));
        }
        return new Criteria().andOperator(Criteria.where("status").is(CompetitionStatus.PUBLISHED), dates);
    }

    @Override
    public Optional<CompetitionDto> getPublishedBySlug(String slug) {
        CompetitionDto cached =
                cache.getOrCreate(ApiCache.COMPETITIONS_TAG, "Competition_Slug" + slug, () -> loadPublicBySlug(slug));
        // The cached copy can be minutes old; the registration state is worked out for this instant.
        return Optional.ofNullable(cached).map(dto -> dto.at(clock.instant()));
    }

    @Override
    public PagedResponse<CompetitionSummaryDto> getAllForAdmin(
            Boolean openForSignUp, PaginationRequest paginationRequest, String basePath) {
        Criteria criteria;
        if (openForSignUp == null) {
            criteria = new Criteria();
        } else if (openForSignUp) {
            criteria = openForSignUp(clock.instant());
        } else {
            criteria = new Criteria().norOperator(openForSignUp(clock.instant()));
        }
        criteria = withinReach(criteria);
        PagedResponse<CompetitionSummaryDto> page =
                loadPage(paginationRequest, criteria, Sort.by(Sort.Order.desc("date"), Sort.Order.asc("name")));
        return PagedResponses.withNavigationLinks(page, uriService, basePath);
    }

    @Override
    public long countOpenForSignUp() {
        return mongoTemplate.count(Query.query(withinReach(openForSignUp(clock.instant()))), Competition.class);
    }

    /** Narrows an admin query to the locations the staff member works at (spec 007 #9102). */
    private Criteria withinReach(Criteria criteria) {
        Criteria reach = locationGuard.reachableCriteria("locationId");
        return reach == null ? criteria : new Criteria().andOperator(criteria, reach);
    }

    /**
     * {@link CompetitionRules#registrationState} is {@code OPEN}, as a query: published, the window has opened and not
     * closed, and there is no limit or a place left.
     */
    private static Criteria openForSignUp(Instant now) {
        return new Criteria()
                .andOperator(
                        Criteria.where("status").is(CompetitionStatus.PUBLISHED),
                        Criteria.where("registrationOpensAt").lte(now),
                        Criteria.where("registrationClosesAt").gt(now),
                        new Criteria()
                                .orOperator(
                                        Criteria.where("competitorLimit").is(null),
                                        Criteria.expr(ComparisonOperators.valueOf("placesTaken")
                                                .lessThan("competitorLimit"))));
    }

    @Override
    public Optional<CompetitionDto> getForAdmin(String id) {
        Competition competition = mongoTemplate.findById(id, Competition.class);
        if (competition == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(competition.getLocationId());
        return Optional.of(CompetitionMapper.toDto(competition, clock.instant(), zone(competition)));
    }

    @Override
    public CompetitionDto create(CreateCompetitionCommand command) {
        locationGuard.requireReach(command.locationId());
        HostingLocation hosting = locationGuard.requireOpen(command.locationId());
        List<Division> divisions = mergeDivisions(command.divisions(), List.of());
        Competition competition = Competition.builder()
                .slug(command.slug())
                .locationId(hosting.id())
                .name(command.name().trim())
                .description(command.description())
                .date(command.date())
                .venue(command.venue())
                .entryFeeCents(command.entryFeeCents())
                .currency(hosting.currency())
                .registrationOpensAt(command.registrationOpensAt())
                .registrationClosesAt(command.registrationClosesAt())
                .competitorLimit(command.competitorLimit())
                .status(CompetitionStatus.DRAFT)
                .divisions(divisions)
                .version(0L)
                .createdOnUtc(auditInfoProvider.currentInstant())
                .createdBy(auditInfoProvider.currentUser())
                .build();

        Competition saved;
        try {
            saved = mongoTemplate.insert(competition);
        } catch (DuplicateKeyException duplicate) {
            throw slugTaken(duplicate);
        }
        afterWrite(AuditAction.Create, saved.getId());
        return CompetitionMapper.toDto(saved, clock.instant(), hosting.timeZone());
    }

    @Override
    public Optional<CompetitionDto> update(String id, UpdateCompetitionCommand command) {
        Competition existing = mongoTemplate.findById(id, Competition.class);
        if (existing == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(existing.getLocationId());
        locationGuard.requireReach(command.locationId());
        if (!EDITABLE.contains(existing.getStatus())) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "A finished or cancelled competition can no longer be edited.");
        }

        List<Division> current = existing.getDivisions() == null ? List.of() : existing.getDivisions();
        List<Division> divisions = mergeDivisions(command.divisions(), current);
        Set<String> kept = divisions.stream().map(Division::getId).collect(Collectors.toSet());
        List<String> removed = current.stream()
                .map(Division::getId)
                .filter(divisionId -> !kept.contains(divisionId))
                .toList();
        if (divisionSignUps.anyActive(id, removed)) {
            throw ApiProblems.conflict(
                    ProblemTypes.DIVISION_HAS_SIGNUPS,
                    "A division you removed still has sign-ups. Move or cancel those sign-ups first.");
        }

        HostingLocation hosting = locationGuard.requireUsable(command.locationId(), existing.getLocationId());
        if (existing.getStatus() == CompetitionStatus.PUBLISHED) {
            // What the public already sees must stay publishable, in the location's zone.
            CompetitionRules.requirePublishable(
                    Competition.builder()
                            .date(command.date())
                            .registrationOpensAt(command.registrationOpensAt())
                            .registrationClosesAt(command.registrationClosesAt())
                            .divisions(divisions)
                            .build(),
                    hosting.timeZone());
        }

        // Field-by-field, so a place taken while the organiser was editing is not overwritten.
        Update update = new Update()
                .set("slug", command.slug())
                .set("locationId", hosting.id())
                .set("name", command.name().trim())
                .set("description", command.description())
                .set("date", command.date())
                .set("venue", command.venue())
                .set("entryFeeCents", command.entryFeeCents())
                .set("currency", hosting.currency())
                .set("registrationOpensAt", command.registrationOpensAt())
                .set("registrationClosesAt", command.registrationClosesAt())
                .set("competitorLimit", command.competitorLimit())
                .set("divisions", divisions);
        Competition saved;
        try {
            saved = modify(id, EDITABLE, false, command.version(), update);
        } catch (DuplicateKeyException duplicate) {
            throw slugTaken(duplicate);
        }
        if (saved == null) {
            throw changedMeanwhile();
        }
        afterWrite(AuditAction.Update, id);
        return Optional.of(CompetitionMapper.toDto(saved, clock.instant(), hosting.timeZone()));
    }

    @Override
    public Optional<CompetitionDto> publish(String id) {
        Competition existing = mongoTemplate.findById(id, Competition.class);
        if (existing == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(existing.getLocationId());
        if (!existing.getStatus().canBecome(CompetitionStatus.PUBLISHED)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Only a draft competition can be published.");
        }
        ZoneId zone = zone(existing);
        if (existing.getLocationId() != null) {
            locationGuard.requireOpen(existing.getLocationId());
        }
        CompetitionRules.requirePublishable(existing, zone);

        // The checks above ran on a copy. The write requires a division too, so an edit that emptied the
        // Competition in the meantime cannot be published.
        Competition saved = modify(
                id,
                Set.of(CompetitionStatus.DRAFT),
                true,
                existing.getVersion(),
                new Update().set("status", CompetitionStatus.PUBLISHED));
        if (saved == null) {
            throw changedMeanwhile();
        }
        afterWrite(AuditAction.Publish, id);
        return Optional.of(CompetitionMapper.toDto(saved, clock.instant(), zone(saved)));
    }

    @Override
    public Optional<CompetitionDto> cancel(String id) {
        Competition existing = mongoTemplate.findById(id, Competition.class);
        if (existing == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(existing.getLocationId());
        if (existing.getStatus() == CompetitionStatus.CANCELLED) {
            return Optional.of(CompetitionMapper.toDto(existing, clock.instant(), zone(existing)));
        }
        if (!existing.getStatus().canBecome(CompetitionStatus.CANCELLED)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "A finished competition can no longer be cancelled.");
        }
        Competition saved = modify(
                id,
                Set.of(CompetitionStatus.DRAFT, CompetitionStatus.PUBLISHED),
                false,
                existing.getVersion(),
                new Update().set("status", CompetitionStatus.CANCELLED));
        if (saved == null) {
            throw changedMeanwhile();
        }
        afterWrite(AuditAction.Update, id);
        return Optional.of(CompetitionMapper.toDto(saved, clock.instant(), zone(saved)));
    }

    @Override
    public Optional<CompetitionDto> finish(String id) {
        Competition existing = mongoTemplate.findById(id, Competition.class);
        if (existing == null) {
            return Optional.empty();
        }
        locationGuard.requireReach(existing.getLocationId());
        if (existing.getStatus() == CompetitionStatus.FINISHED) {
            return Optional.of(CompetitionMapper.toDto(existing, clock.instant(), zone(existing)));
        }
        if (!existing.getStatus().canBecome(CompetitionStatus.FINISHED)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Only a published competition can be finished.");
        }
        Competition saved = modify(
                id,
                Set.of(CompetitionStatus.PUBLISHED),
                false,
                existing.getVersion(),
                new Update().set("status", CompetitionStatus.FINISHED));
        if (saved == null) {
            throw changedMeanwhile();
        }
        afterWrite(AuditAction.Update, id);
        return Optional.of(CompetitionMapper.toDto(saved, clock.instant(), zone(saved)));
    }

    @Override
    public Optional<CompetitionDto> getPublicById(String id) {
        Query query = Query.query(Criteria.where("_id").is(id).and("status").in(CompetitionStatus.PUBLIC));
        return Optional.ofNullable(mongoTemplate.findOne(query, Competition.class))
                .map(competition -> CompetitionMapper.toDto(competition, clock.instant(), zone(competition)));
    }

    @Override
    public boolean takePlace(String id) {
        Competition current = mongoTemplate.findById(id, Competition.class);
        if (current == null || current.getStatus() != CompetitionStatus.PUBLISHED) {
            return false;
        }
        Criteria filter = Criteria.where("_id").is(id).and("status").is(CompetitionStatus.PUBLISHED);
        Integer limit = current.getCompetitorLimit();
        if (limit == null) {
            filter.and("competitorLimit").is(null);
        } else {
            // The limit read above is part of the guard: an organiser changing it in between makes this miss, not
            // overshoot. The caller sees "full" and may retry.
            filter.and("competitorLimit").is(limit).and("placesTaken").lt(limit);
        }
        boolean taken = mongoTemplate
                        .updateFirst(Query.query(filter), new Update().inc("placesTaken", 1), Competition.class)
                        .getModifiedCount()
                == 1;
        if (taken) {
            cache.removeByTag(ApiCache.COMPETITIONS_TAG);
        }
        return taken;
    }

    @Override
    public void releasePlace(String id) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id).and("placesTaken").gt(0)),
                new Update().inc("placesTaken", -1),
                Competition.class);
        cache.removeByTag(ApiCache.COMPETITIONS_TAG);
    }

    /**
     * Applies an organiser write only to the copy it was made from: same version, an expected status, and with
     * {@code requireDivision} at least one division. Counts the write in {@code version}.
     *
     * @return the updated competition, or null when the stored one no longer matches
     */
    private Competition modify(
            String id, Set<CompetitionStatus> expected, boolean requireDivision, Long version, Update update) {
        update.set("updatedAt", auditInfoProvider.currentInstant())
                .set("updatedBy", auditInfoProvider.currentUser())
                .inc("version", 1);
        Criteria filter = Criteria.where("_id")
                .is(id)
                .and("status")
                .in(expected)
                .and("version")
                .is(version);
        if (requireDivision) {
            filter.and("divisions.0").exists(true);
        }
        return mongoTemplate.findAndModify(
                Query.query(filter), update, FindAndModifyOptions.options().returnNew(true), Competition.class);
    }

    /** Keeps the id of a division the competition already has, and gives a new division an id. */
    private static List<Division> mergeDivisions(List<DivisionDto> incoming, List<Division> current) {
        Map<String, Division> known = current.stream().collect(Collectors.toMap(Division::getId, Function.identity()));
        List<Division> merged = new ArrayList<>();
        for (DivisionDto dto : incoming == null ? List.<DivisionDto>of() : incoming) {
            if (dto.id() != null && !known.containsKey(dto.id())) {
                throw ApiProblems.validation(
                        "Divisions", "Division " + dto.id() + " is not part of this competition.", "UNKNOWN_DIVISION");
            }
            String id = dto.id() != null ? dto.id() : new ObjectId().toHexString();
            Division division = CompetitionMapper.toDivision(dto, id);
            // The form never sends results; a division kept keeps its podium.
            if (dto.id() != null) {
                division.setResult(known.get(dto.id()).getResult());
            }
            merged.add(division);
        }
        if (merged.stream().map(Division::getId).distinct().count() != merged.size()
                || CompetitionRules.hasDuplicateDivisions(merged)) {
            throw ApiProblems.validation(
                    "Divisions",
                    "Each division must be a different combination of discipline, gender, age category, belt and"
                            + " weight class.",
                    "DUPLICATE_DIVISION");
        }
        return merged;
    }

    private CompetitionDto loadPublicBySlug(String slug) {
        Query query = Query.query(Criteria.where("slug").is(slug).and("status").in(CompetitionStatus.PUBLIC));
        Competition competition = mongoTemplate.findOne(query, Competition.class);
        return competition == null ? null : CompetitionMapper.toDto(competition, clock.instant(), zone(competition));
    }

    private PagedResponse<CompetitionSummaryDto> loadPage(
            PaginationRequest paginationRequest, Criteria criteria, Sort sort) {
        Query query = Query.query(criteria);
        long totalItems = mongoTemplate.count(query, Competition.class);
        query.with(PageRequest.of(paginationRequest.page() - 1, paginationRequest.pageSize(), sort));
        Instant now = clock.instant();
        java.util.Map<String, ZoneId> zones = locationGuard.zones();
        List<CompetitionSummaryDto> competitions = mongoTemplate.find(query, Competition.class).stream()
                .map(competition -> CompetitionMapper.toSummary(
                        competition, now, zones.getOrDefault(competition.getLocationId(), CompetitionRules.ZONE)))
                .toList();
        return PagedResponses.of(competitions, paginationRequest, totalItems);
    }

    private PagedResponse<CompetitionSummaryDto> atNow(PagedResponse<CompetitionSummaryDto> cached) {
        Instant now = clock.instant();
        return new PagedResponse<>(
                cached.data().stream().map(summary -> summary.at(now)).toList(), cached.pagination());
    }

    private ZoneId zone(Competition competition) {
        return locationGuard.zoneOf(competition.getLocationId());
    }

    private void afterWrite(AuditAction action, String id) {
        auditRecorder.record(action, Competition.ENTITY_NAME, id, 1);
        cache.removeByTag(ApiCache.COMPETITIONS_TAG);
    }

    private static OptimisticLockingFailureException changedMeanwhile() {
        // ApiExceptionHandler answers 409 urn:bjjeire:conflict, telling the caller to reload and retry.
        return new OptimisticLockingFailureException(
                "The competition was changed by another save. Reload it and retry.");
    }

    private static RuntimeException slugTaken(DuplicateKeyException duplicate) {
        RuntimeException conflict =
                ApiProblems.conflict(ProblemTypes.CONFLICT, "Another competition already uses this slug.");
        conflict.addSuppressed(duplicate);
        return conflict;
    }
}
