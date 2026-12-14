package com.bjjeire.api.timetable;

import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import java.util.List;
import java.util.Map;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Fills the next eight weeks of sessions. One copy runs at a time (spec 008, #9150). */
@Component
public class ClassSessionSweep {
    private final MongoTemplate mongoTemplate;
    private final FeatureFlagService featureFlags;
    private final ClassSessionGenerator generator;

    /** @param mongoTemplate classes @param featureFlags Gym @param generator the writer */
    public ClassSessionSweep(
            MongoTemplate mongoTemplate, FeatureFlagService featureFlags, ClassSessionGenerator generator) {
        this.mongoTemplate = mongoTemplate;
        this.featureFlags = featureFlags;
        this.generator = generator;
    }

    /** Daily. A second copy finds the lock taken and skips. Each occurrence is written once. */
    @Scheduled(cron = "${bjj-platform.gym.session-sweep-cron:0 15 4 * * *}", zone = "UTC")
    @SchedulerLock(name = "classSessionSweep", lockAtMostFor = "PT30M")
    public void sweep() {
        if (!featureFlags.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous())) {
            return;
        }
        Map<String, Map<String, Boolean>> locations = featureFlags.locations();
        List<TimetableClass> classes =
                mongoTemplate.find(Query.query(Criteria.where("active").is(true)), TimetableClass.class);
        for (TimetableClass timetableClass : classes) {
            if (gymOn(locations, timetableClass.getLocationId())) {
                generator.generate(timetableClass);
            }
        }
    }

    private static boolean gymOn(Map<String, Map<String, Boolean>> locations, String locationId) {
        Map<String, Boolean> flags = locations.get(locationId);
        return flags != null && Boolean.TRUE.equals(flags.get(FeatureFlag.GYM.wireName()));
    }
}
