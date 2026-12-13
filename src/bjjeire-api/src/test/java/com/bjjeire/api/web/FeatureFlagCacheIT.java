package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.feature.FeatureSetting;
import com.bjjeire.api.feature.FeatureSettingChanged;
import com.bjjeire.api.feature.FeatureSettingChangedListener;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One instance sees its own write at once. Another waits for the event or for the 30 second cache. */
class FeatureFlagCacheIT extends MongoIntegrationTest {
    @Test
    void shouldSeeALocalWriteAtOnceAndARemoteWriteAfterTheTtl() {
        AdjustableClock clock = new AdjustableClock(FIXED_NOW);
        FeatureFlagServiceImpl writer = service(clock);
        FeatureFlagServiceImpl reader = service(clock);
        assertThat(writer.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isFalse();
        assertThat(reader.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isFalse();

        mongoTemplate.insert(gymOn());
        writer.evict();

        assertThat(writer.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isTrue();
        assertThat(reader.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isFalse();
        clock.advance(FeatureFlagServiceImpl.CACHE_TTL);
        assertThat(reader.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isTrue();
    }

    @Test
    void shouldDropTheCacheWhenTheChangeEventArrives() {
        AdjustableClock clock = new AdjustableClock(FIXED_NOW);
        FeatureFlagServiceImpl reader = service(clock);
        assertThat(reader.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isFalse();
        mongoTemplate.insert(gymOn());

        new FeatureSettingChangedListener(reader).onFeatureSettingChanged(new FeatureSettingChanged("Gym"));

        assertThat(reader.isEnabled(FeatureFlag.GYM, FeatureFlagContext.anonymous()))
                .isTrue();
    }

    private FeatureFlagServiceImpl service(Clock clock) {
        return new FeatureFlagServiceImpl(
                new BjjEireProperties(null, null, null, null, null, Map.of()),
                () -> mongoTemplate.findAll(FeatureSetting.class).stream()
                        .map(setting -> new FeatureSettingSnapshot(
                                setting.getFeature(),
                                setting.getScope(),
                                setting.getLocationIds(),
                                setting.getReadOnlyUntil()))
                        .toList(),
                OrganisationEntitlements.of(Set.copyOf(FeatureCatalogue.storedWireNames())),
                OpenLocations.NONE,
                clock);
    }

    private static FeatureSetting gymOn() {
        return FeatureSetting.builder()
                .feature("Gym")
                .scope("allLocations")
                .agent(false)
                .version(1L)
                .build();
    }

    private static final class AdjustableClock extends Clock {
        private Instant now;

        private AdjustableClock(Instant now) {
            this.now = now;
        }

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
