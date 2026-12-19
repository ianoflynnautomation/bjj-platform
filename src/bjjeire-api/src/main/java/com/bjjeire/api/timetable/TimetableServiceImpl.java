package com.bjjeire.api.timetable;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.GymLocations;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** Classes and sessions. The public week is cached. Admin reads are not. */
@Service
public class TimetableServiceImpl implements TimetableService {
    private static final Pattern TIME = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");

    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final GymLocations gymLocations;
    private final ClassSessionGenerator generator;
    private final ApiCache apiCache;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;

    /** Wires the collaborators. */
    public TimetableServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            GymLocations gymLocations,
            ClassSessionGenerator generator,
            ApiCache apiCache,
            AuditRecorder auditRecorder,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.gymLocations = gymLocations;
        this.generator = generator;
        this.apiCache = apiCache;
        this.auditRecorder = auditRecorder;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public TimetableClassDto createClass(SaveClassCommand command) {
        check(command);
        TimetableClass timetableClass = copy(new TimetableClass(), command);
        timetableClass.setId(new ObjectId().toHexString());
        timetableClass.setVersion(0L);
        mongoTemplate.insert(timetableClass);
        generator.generate(timetableClass);
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Create, TimetableClass.ENTITY_NAME, timetableClass.getId(), 1);
        return toDto(timetableClass);
    }

    @Override
    public TimetableClassDto updateClass(String id, SaveClassCommand command) {
        TimetableClass timetableClass = requireClass(id);
        Versions.requireMatch(command.version(), timetableClass.getVersion());
        check(command);
        copy(timetableClass, command);
        timetableClass.setVersion(command.version() + 1);
        mongoTemplate.save(timetableClass);
        generator.generate(timetableClass);
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Update, TimetableClass.ENTITY_NAME, timetableClass.getId(), 1);
        return toDto(timetableClass);
    }

    @Override
    public PagedResponse<TimetableClassDto> classes(PaginationRequest page) {
        Set<String> locations = gymLocations.openToStaff();
        if (locations.isEmpty()) {
            return PagedResponses.of(List.of(), page, 0);
        }
        Query query = Query.query(Criteria.where("locationId").in(locations));
        long total = mongoTemplate.count(query, TimetableClass.class);
        query.with(Sort.by("name"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<TimetableClassDto> items = mongoTemplate.find(query, TimetableClass.class).stream()
                .map(TimetableServiceImpl::toDto)
                .toList();
        return PagedResponses.of(items, page, total);
    }

    @Override
    public ClassSessionDto updateSession(String id, UpdateSessionCommand command) {
        ClassSession session = requireSession(id);
        guard(session.getLocationId());
        Versions.requireMatch(command.version(), session.getVersion());
        if (command.startsAt() != null) {
            session.setStartsAt(parseInstant(command.startsAt()));
        }
        if (command.endsAt() != null) {
            session.setEndsAt(parseInstant(command.endsAt()));
        }
        if (command.coachIds() != null) {
            session.setCoachIds(List.copyOf(command.coachIds()));
        }
        session.setVersion(command.version() + 1);
        try {
            mongoTemplate.save(session);
        } catch (DuplicateKeyException exception) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "That session already exists at this time.");
        }
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Update, ClassSession.ENTITY_NAME, session.getId(), 1);
        return toDto(session);
    }

    @Override
    public List<ClassSessionDto> adminSessions(String locationId, LocalDate from) {
        guard(locationId);
        return loadWeek(locationId, from == null ? today(locationId) : from, false);
    }

    @Override
    public ClassSessionDto cancelSession(String id, long version) {
        ClassSession session = requireSession(id);
        guard(session.getLocationId());
        Versions.requireMatch(version, session.getVersion());
        if (!ClassSession.SCHEDULED.equals(session.getState())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This session is not scheduled.");
        }
        session.setState(ClassSession.CANCELLED);
        session.setVersion(version + 1);
        mongoTemplate.save(session);
        String sessionId = session.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new ClassSessionCancelled(sessionId)));
        apiCache.removeByTag(ApiCache.GYM_TAG);
        auditRecorder.record(AuditAction.Update, ClassSession.ENTITY_NAME, sessionId, 1);
        return toDto(session);
    }

    @Override
    public List<ClassSessionDto> week(String locationId, LocalDate from) {
        featureGuard.require(FeatureFlag.GYM, locationId);
        LocalDate start = from == null ? today(locationId) : from;
        String key = "week:" + locationId + ":" + start;
        return apiCache.getOrCreate(ApiCache.GYM_TAG, key, () -> loadWeek(locationId, start, true));
    }

    @Override
    public boolean reservePlace(String sessionId) {
        boolean reserved = generator.reserve(sessionId);
        if (reserved) {
            apiCache.removeByTag(ApiCache.GYM_TAG);
        }
        return reserved;
    }

    @Override
    public void releasePlace(String sessionId) {
        generator.release(sessionId);
        apiCache.removeByTag(ApiCache.GYM_TAG);
    }

    private List<ClassSessionDto> loadWeek(String locationId, LocalDate start, boolean scheduledOnly) {
        ZoneId zone = locationGuard.zoneOf(locationId);
        Instant from = start.atStartOfDay(zone).toInstant();
        Instant to = start.plusDays(7).atStartOfDay(zone).toInstant();
        Criteria criteria = Criteria.where("locationId")
                .is(locationId)
                .and("startsAt")
                .gte(from)
                .lt(to);
        if (scheduledOnly) {
            criteria = criteria.and("state").is(ClassSession.SCHEDULED);
        }
        Query query = Query.query(criteria).with(Sort.by("startsAt"));
        return mongoTemplate.find(query, ClassSession.class).stream()
                .map(TimetableServiceImpl::toDto)
                .toList();
    }

    private void check(SaveClassCommand command) {
        locationGuard.requireOpen(command.locationId());
        featureGuard.require(FeatureFlag.GYM, command.locationId());
        locationGuard.requireReach(command.locationId());
        if (command.weekday() < 1 || command.weekday() > 7) {
            throw ApiProblems.validation("Weekday", "Use a weekday from 1 to 7.", "WEEKDAY_INVALID");
        }
        if (!TIME.matcher(command.startsAt()).matches()) {
            throw ApiProblems.validation("StartsAt", "Use a time like 19:00.", "TIME_INVALID");
        }
        if (!TimetableClass.knownDiscipline(command.discipline())) {
            throw ApiProblems.validation("Discipline", "Choose a discipline.", "DISCIPLINE_UNKNOWN");
        }
        if (!TimetableClass.knownBooking(command.booking())) {
            throw ApiProblems.validation("Booking", "Choose how booking works.", "BOOKING_UNKNOWN");
        }
    }

    private void guard(String locationId) {
        locationGuard.requireOpen(locationId);
        featureGuard.require(FeatureFlag.GYM, locationId);
        locationGuard.requireReach(locationId);
    }

    private LocalDate today(String locationId) {
        return LocalDate.now(clock.withZone(locationGuard.zoneOf(locationId)));
    }

    private TimetableClass requireClass(String id) {
        TimetableClass timetableClass = mongoTemplate.findById(id, TimetableClass.class);
        if (timetableClass == null) {
            throw ApiProblems.notFound();
        }
        guard(timetableClass.getLocationId());
        return timetableClass;
    }

    private ClassSession requireSession(String id) {
        ClassSession session = mongoTemplate.findById(id, ClassSession.class);
        if (session == null) {
            throw ApiProblems.notFound();
        }
        return session;
    }

    private static Instant parseInstant(String raw) {
        try {
            return Instant.parse(raw);
        } catch (DateTimeParseException exception) {
            throw ApiProblems.validation("StartsAt", "Use an instant.", "INSTANT_INVALID");
        }
    }

    private static TimetableClass copy(TimetableClass timetableClass, SaveClassCommand command) {
        timetableClass.setName(command.name().trim());
        timetableClass.setLocationId(command.locationId());
        timetableClass.setDiscipline(command.discipline());
        timetableClass.setCoachIds(command.coachIds() == null ? List.of() : List.copyOf(command.coachIds()));
        timetableClass.setWeekday(command.weekday());
        timetableClass.setStartsAt(command.startsAt());
        timetableClass.setDurationMinutes(command.durationMinutes());
        timetableClass.setCapacity(command.capacity());
        timetableClass.setUsualSize(command.usualSize());
        timetableClass.setBooking(command.booking());
        timetableClass.setActive(command.active());
        return timetableClass;
    }

    private static TimetableClassDto toDto(TimetableClass timetableClass) {
        return new TimetableClassDto(
                timetableClass.getId(),
                timetableClass.getLocationId(),
                timetableClass.getName(),
                timetableClass.getDiscipline(),
                timetableClass.getCoachIds(),
                timetableClass.getWeekday(),
                timetableClass.getStartsAt(),
                timetableClass.getDurationMinutes(),
                timetableClass.getCapacity(),
                timetableClass.getBooking(),
                timetableClass.isActive(),
                timetableClass.getVersion(),
                timetableClass.getUsualSize());
    }

    private static ClassSessionDto toDto(ClassSession session) {
        return new ClassSessionDto(
                session.getId(),
                session.getClassId(),
                session.getLocationId(),
                session.getStartsAt(),
                session.getEndsAt(),
                session.getCoachIds(),
                session.getCapacity(),
                session.getBooked(),
                session.getState(),
                session.getVersion());
    }
}
