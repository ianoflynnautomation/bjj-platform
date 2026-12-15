package com.bjjeire.api.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** A rotating code is valid for its window and one window either side, and nowhere else. */
class RotatingCodesTest {
    private static final byte[] KEY = "test-attendance-code-key-32bytes".getBytes(StandardCharsets.UTF_8);
    private static final Instant AT = Instant.parse("2026-05-31T00:00:00Z");
    private static final String MEMBER = "c10000000000000000000001";

    @Test
    void shouldAcceptOneWindowOfSkewAndRefuseTwo() {
        String code = RotatingCodes.code(KEY, MEMBER, AT);

        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT)).isTrue();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.minusSeconds(30)))
                .isTrue();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.plusSeconds(30))).isTrue();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.minusSeconds(60)))
                .isFalse();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.plusSeconds(60))).isFalse();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.plusSeconds(31))).isTrue();
        assertThat(RotatingCodes.matches(KEY, MEMBER, code, AT.plusSeconds(61))).isFalse();
    }

    @Test
    void shouldRecomputeAStaticCodeAndChangeItWhenTheGenerationChanges() {
        String first = RotatingCodes.staticCode(KEY, MEMBER, 1);
        assertThat(RotatingCodes.staticCode(KEY, MEMBER, 1)).isEqualTo(first);
        assertThat(first).hasSize(RotatingCodes.STATIC_LENGTH);
        assertThat(RotatingCodes.staticCode(KEY, MEMBER, 2)).isNotEqualTo(first);
        assertThat(RotatingCodes.hashEquals(RotatingCodes.sha256Hex(first), first))
                .isTrue();
        assertThat(RotatingCodes.hashEquals(RotatingCodes.sha256Hex(first), "someone-else"))
                .isFalse();
    }
}
