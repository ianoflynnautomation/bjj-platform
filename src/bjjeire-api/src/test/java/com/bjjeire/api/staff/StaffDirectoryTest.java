package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.bjjeire.api.common.StaffRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Spec 007 FR-005, #9105: a change made on another copy of the API reaches this one within 30 seconds, so a role change
 * or removal applies within a minute. A change made on this copy applies at once.
 */
@Tag("#9105")
class StaffDirectoryTest {
    private static final String ID = "5af000000000000000000002";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-05-31T00:00:00Z"));
    private final MongoTemplate mongoTemplate = mock(MongoTemplate.class);
    private final StaffDirectory directory = new StaffDirectory(mongoTemplate, clock);

    @Test
    void shouldSeeAChangeFromAnotherCopyWithinThirtySeconds() {
        given(mongoTemplate.findById(eq(ID), eq(StaffLogin.class))).willReturn(login(StaffRole.MANAGER));
        assertThat(directory.login(ID).orElseThrow().getRole()).isEqualTo(StaffRole.MANAGER);

        given(mongoTemplate.findById(eq(ID), eq(StaffLogin.class))).willReturn(login(StaffRole.COACH));
        clock.advance(Duration.ofSeconds(29));
        assertThat(directory.login(ID).orElseThrow().getRole()).isEqualTo(StaffRole.MANAGER);

        clock.advance(Duration.ofSeconds(2));
        assertThat(directory.login(ID).orElseThrow().getRole()).isEqualTo(StaffRole.COACH);
    }

    @Test
    void shouldSeeAChangeOnThisCopyAtOnce() {
        given(mongoTemplate.findById(eq(ID), eq(StaffLogin.class))).willReturn(login(StaffRole.MANAGER));
        directory.login(ID);

        given(mongoTemplate.findById(eq(ID), eq(StaffLogin.class))).willReturn(login(StaffRole.COACH));
        directory.evictLogin(ID);

        assertThat(directory.login(ID).orElseThrow().getRole()).isEqualTo(StaffRole.COACH);
    }

    private static StaffLogin login(StaffRole role) {
        return StaffLogin.builder()
                .id(ID)
                .role(role)
                .state(StaffLoginState.ACTIVE)
                .build();
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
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
