package com.bjjeire.api.timetable;

import com.bjjeire.api.organisation.LocationGuard;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Writes the next eight weeks of sessions, and takes a place only while the count still matches. */
@Component
@Slf4j
class ClassSessionGenerator {
    static final int WEEKS = 8;

    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final Clock clock;

    /** @param mongoTemplate sessions @param locationGuard the location zone @param clock the test clock */
    ClassSessionGenerator(MongoTemplate mongoTemplate, LocationGuard locationGuard, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.clock = clock;
    }

    /** Inserts each occurrence that is not already stored. A duplicate key is the other copy winning. */
    void generate(TimetableClass timetableClass) {
        if (!timetableClass.isActive()) {
            return;
        }
        ZoneId zone = locationGuard.zoneOf(timetableClass.getLocationId());
        LocalDate start = LocalDate.now(clock.withZone(zone));
        LocalDate end = start.plusWeeks(WEEKS);
        int shift =
                Math.floorMod(timetableClass.getWeekday() - start.getDayOfWeek().getValue(), 7);
        LocalTime time = LocalTime.parse(timetableClass.getStartsAt());
        for (LocalDate day = start.plusDays(shift); day.isBefore(end); day = day.plusWeeks(1)) {
            insert(timetableClass, day.atTime(time).atZone(zone).toInstant());
        }
    }

    /** @return whether this call took the place */
    boolean reserve(String sessionId) {
        ClassSession session = mongoTemplate.findById(sessionId, ClassSession.class);
        if (session == null || !ClassSession.SCHEDULED.equals(session.getState())) {
            return false;
        }
        List<Criteria> parts = new ArrayList<>();
        parts.add(Criteria.where("_id").is(sessionId));
        parts.add(Criteria.where("booked").is(session.getBooked()));
        if (session.getCapacity() != null) {
            parts.add(Criteria.where("booked").lt(session.getCapacity()));
        }
        Query query = new Query(new Criteria().andOperator(parts));
        Update update = new Update().inc("booked", 1);
        ClassSession updated = mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), ClassSession.class);
        return updated != null;
    }

    private void insert(TimetableClass timetableClass, Instant starts) {
        ClassSession session = ClassSession.builder()
                .id(new ObjectId().toHexString())
                .classId(timetableClass.getId())
                .locationId(timetableClass.getLocationId())
                .startsAt(starts)
                .endsAt(starts.plus(Duration.ofMinutes(timetableClass.getDurationMinutes())))
                .coachIds(timetableClass.getCoachIds() == null ? List.of() : List.copyOf(timetableClass.getCoachIds()))
                .capacity(timetableClass.getCapacity())
                .booked(0)
                .state(ClassSession.SCHEDULED)
                .version(0L)
                .build();
        try {
            mongoTemplate.insert(session);
        } catch (DuplicateKeyException exception) {
            log.debug("Session for class {} at {} already stored", timetableClass.getId(), starts);
        }
    }
}
