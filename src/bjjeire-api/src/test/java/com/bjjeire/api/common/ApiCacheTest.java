package com.bjjeire.api.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ApiCacheTest {
    private final ApiCache cache = new ApiCache();

    /**
     * #6016, SC-006: a stock, price or visibility change shows on Shop within a minute. A write evicts only the replica
     * that served it, so on the others the merch region's expiry is the bound.
     */
    @Test
    @Tag("#6016")
    void merchRegionExpiresWithinTheShopsOneMinuteBound() {
        assertThat(cache.expiration(ApiCache.MERCH_TAG)).isLessThanOrEqualTo(Duration.ofSeconds(30));
        assertThat(cache.expiration(ApiCache.BJJEIRE_COMPETITIONS_TAG)).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void getOrCreateLoadsOnceAndCaches() {
        AtomicInteger loads = new AtomicInteger();

        String first =
                cache.getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", () -> "value-" + loads.incrementAndGet());
        String second =
                cache.getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", () -> "value-" + loads.incrementAndGet());

        assertThat(first).isEqualTo("value-1");
        assertThat(second).isEqualTo("value-1");
        assertThat(loads.get()).isEqualTo(1);
    }

    @Test
    void removeByTagClearsOnlyThatRegion() {
        cache.put(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", "gym");
        cache.put(ApiCache.MERCH_TAG, "key", "store");

        cache.removeByTag(ApiCache.BJJEIRE_COMPETITIONS_TAG);

        assertThat(cache.<String>getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", () -> "reloaded"))
                .isEqualTo("reloaded");
        assertThat(cache.<String>getOrCreate(ApiCache.MERCH_TAG, "key", () -> "reloaded"))
                .isEqualTo("store");
    }

    @Test
    void removeEvictsSingleKey() {
        cache.put(ApiCache.BJJEIRE_COMPETITIONS_TAG, "a", "1");
        cache.put(ApiCache.BJJEIRE_COMPETITIONS_TAG, "b", "2");

        cache.remove(ApiCache.BJJEIRE_COMPETITIONS_TAG, "a");

        assertThat(cache.<String>getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "a", () -> "reloaded"))
                .isEqualTo("reloaded");
        assertThat(cache.<String>getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "b", () -> "reloaded"))
                .isEqualTo("2");
    }

    @Test
    void nullLoaderResultIsNotCached() {
        AtomicInteger loads = new AtomicInteger();

        assertThat(cache.<String>getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "missing", () -> {
                    loads.incrementAndGet();
                    return null;
                }))
                .isNull();
        assertThat(cache.<String>getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "missing", () -> {
                    loads.incrementAndGet();
                    return null;
                }))
                .isNull();

        assertThat(loads.get()).isEqualTo(2);
    }

    @Test
    void unknownTagIsRejected() {
        assertThatThrownBy(() -> cache.put("nope", "key", "value")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publishesHitAndMissCountersWhenAMeterRegistryIsPresent() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ApiCache measured = new ApiCache(registry);

        measured.getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", () -> "value");
        measured.getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, "key", () -> "other");

        assertThat(registry.get("cache.gets")
                        .tag("cache", "api.cache")
                        .tag("region", ApiCache.BJJEIRE_COMPETITIONS_TAG)
                        .tag("result", "miss")
                        .functionCounter()
                        .count())
                .isEqualTo(1);
        assertThat(registry.get("cache.gets")
                        .tag("cache", "api.cache")
                        .tag("region", ApiCache.BJJEIRE_COMPETITIONS_TAG)
                        .tag("result", "hit")
                        .functionCounter()
                        .count())
                .isEqualTo(1);
    }
}
