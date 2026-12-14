package com.bjjeire.api.membership;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The membership state machine. The requirement issue for hand payments owns the HTTP tier, not this table. */
class MembershipTransitionsTest {

    @ParameterizedTest
    @CsvSource({
        "trial, active, recurring",
        "active, frozen, recurring",
        "frozen, active, recurring",
        "active, pastDue, recurring",
        "pastDue, active, recurring",
        "pastDue, cancelled, recurring",
        "active, cancelling, recurring",
        "cancelling, cancelled, recurring",
        "active, cancelled, recurring",
        "trial, cancelled, recurring",
        "active, ended, fixedTerm",
        "active, ended, classPack"
    })
    void shouldAllowTheLegalMoves(String from, String to, String planKind) {
        assertThat(MembershipTransitions.allowed(from, to, planKind)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
        "frozen, cancelled, recurring",
        "active, ended, recurring",
        "active, ended, dropIn",
        "active, ended, free",
        "ended, active, fixedTerm",
        "cancelled, active, recurring",
        "frozen, pastDue, recurring"
    })
    void shouldRefuseAnIllegalMove(String from, String to, String planKind) {
        assertThat(MembershipTransitions.allowed(from, to, planKind)).isFalse();
    }
}
