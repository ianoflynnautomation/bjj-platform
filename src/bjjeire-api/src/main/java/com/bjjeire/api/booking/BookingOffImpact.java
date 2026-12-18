package com.bjjeire.api.booking;

import com.bjjeire.api.feature.FeatureOffImpact;
import com.bjjeire.api.web.FeatureFlag;
import java.time.Clock;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Warns an owner who narrows Booking where future bookings are held (#9204). Bookings are kept and come back when the
 * feature does (ADR-0032: switching off never deletes).
 */
@Component
public class BookingOffImpact implements FeatureOffImpact {
    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    /** @param mongoTemplate bookings @param clock the test clock */
    public BookingOffImpact(MongoTemplate mongoTemplate, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.clock = clock;
    }

    @Override
    public String feature() {
        return FeatureFlag.BOOKING.wireName();
    }

    @Override
    public List<String> impactOf(String nextScope, List<String> locationIds) {
        Criteria future = Criteria.where("state")
                .in(Booking.BOOKED, Booking.WAITLISTED)
                .and("startsAt")
                .gt(clock.instant());
        if (!"off".equals(nextScope)) {
            future = future.and("locationId").nin(locationIds == null ? List.of() : locationIds);
        }
        long count = mongoTemplate.count(Query.query(future), Booking.class);
        if (count == 0) {
            return List.of();
        }
        String bookings = count == 1 ? "1 future booking is" : count + " future bookings are";
        return List.of(bookings + " held at the locations you switch off. Members can no longer see or cancel them"
                + " online, and the waitlist stops moving. The bookings are kept.");
    }
}
