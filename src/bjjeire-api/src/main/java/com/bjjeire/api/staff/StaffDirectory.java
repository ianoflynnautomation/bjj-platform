package com.bjjeire.api.staff;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Logins and support grants as they stand now, read through a cache that each copy of the API keeps for
 * {@value #TTL_SECONDS} seconds (spec 007 FR-005, research R9). A change made on this copy evicts its entry at once; on
 * another copy it is seen within {@value #TTL_SECONDS} seconds, so a role change or removal applies within a minute
 * without shortening tokens. The cache reads time from the application clock.
 */
@Component
public class StaffDirectory {
    static final long TTL_SECONDS = 30;

    private final MongoTemplate mongoTemplate;
    private final Cache<String, Optional<StaffLogin>> logins;
    private final Cache<String, Optional<SupportGrant>> grants;

    public StaffDirectory(MongoTemplate mongoTemplate, Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.logins = cache(clock);
        this.grants = cache(clock);
    }

    private static <V> Cache<String, V> cache(Clock clock) {
        return Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(TTL_SECONDS))
                .ticker(() -> TimeUnit.MILLISECONDS.toNanos(clock.millis()))
                .maximumSize(10_000)
                .build();
    }

    /** The login with this id, at most {@value #TTL_SECONDS} seconds old. */
    public Optional<StaffLogin> login(String id) {
        return logins.get(id, key -> Optional.ofNullable(mongoTemplate.findById(key, StaffLogin.class)));
    }

    /** The grant with this id, at most {@value #TTL_SECONDS} seconds old. */
    public Optional<SupportGrant> grant(String id) {
        return grants.get(id, key -> Optional.ofNullable(mongoTemplate.findById(key, SupportGrant.class)));
    }

    /** Called after any change to a login on this copy. */
    public void evictLogin(String id) {
        logins.invalidate(id);
    }

    /** Called after any change to a grant on this copy. */
    public void evictGrant(String id) {
        grants.invalidate(id);
    }

    /** Forgets everything; tests that wipe the collections call it. */
    public void clear() {
        logins.invalidateAll();
        grants.invalidateAll();
    }
}
