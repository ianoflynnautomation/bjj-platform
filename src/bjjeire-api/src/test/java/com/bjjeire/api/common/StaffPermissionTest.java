package com.bjjeire.api.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Spec 007 FR-001a, cell by cell. Columns: owner, manager, coach, front desk. Every permission and every role is in the
 * table, so a new one cannot be added without saying who has it.
 */
@Tag("#9103")
class StaffPermissionTest {
    private static final boolean Y = true;
    private static final boolean N = false;

    static Stream<Arguments> table() {
        return Stream.of(
                Arguments.of(StaffPermission.COMPETITION_VIEW, new boolean[] {Y, Y, Y, N}),
                Arguments.of(StaffPermission.COMPETITION_EDIT, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.SIGN_UP_VIEW, new boolean[] {Y, Y, Y, Y}),
                Arguments.of(StaffPermission.SIGN_UP_MANAGE, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.RESULT_RECORD, new boolean[] {Y, Y, Y, N}),
                Arguments.of(StaffPermission.SHOP_MANAGE, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.ORDER_VIEW, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.ORDER_DISPATCH, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.REFUND, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.MONEY_FIGURES, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.LOCATION_VIEW, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.ORGANISATION_MANAGE, new boolean[] {Y, N, N, N}),
                Arguments.of(StaffPermission.MEMBER_VIEW, new boolean[] {Y, Y, Y, Y}),
                Arguments.of(StaffPermission.MEMBER_MANAGE, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.PAYMENT_RECORD, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.PLAN_MANAGE, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.TIMETABLE_MANAGE, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.ATTENDANCE_RECORD, new boolean[] {Y, Y, Y, Y}),
                Arguments.of(StaffPermission.BELT_SETUP, new boolean[] {Y, N, N, N}),
                Arguments.of(StaffPermission.BELT_PROMOTE, new boolean[] {Y, Y, Y, N}),
                Arguments.of(StaffPermission.BOOKING_MANAGE, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.POS_SELL, new boolean[] {Y, Y, N, Y}),
                Arguments.of(StaffPermission.TILL_CLOSE, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.DASHBOARD_VIEW, new boolean[] {Y, Y, Y, Y}),
                Arguments.of(StaffPermission.REPORT_VIEW, new boolean[] {Y, Y, N, N}),
                Arguments.of(StaffPermission.INSIGHTS_VIEW, new boolean[] {Y, Y, Y, N}));
    }

    private static final StaffRole[] COLUMNS = {
        StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH, StaffRole.FRONT_DESK
    };

    @ParameterizedTest(name = "{0}")
    @MethodSource("table")
    void shouldGrantEachPermissionToExactlyTheRolesInTheTable(StaffPermission permission, boolean[] expected) {
        for (int column = 0; column < COLUMNS.length; column++) {
            assertThat(permission.permits(COLUMNS[column]))
                    .as("%s for %s", permission, COLUMNS[column])
                    .isEqualTo(expected[column]);
        }
    }

    @Test
    void shouldListEveryPermissionAndEveryRoleInTheTable() {
        assertThat(table().map(arguments -> arguments.get()[0])).containsExactlyInAnyOrder(StaffPermission.values());
        assertThat(COLUMNS).containsExactlyInAnyOrder(StaffRole.values());
    }

    @Test
    void shouldRefuseANullRole() {
        assertThat(Arrays.stream(StaffPermission.values()).anyMatch(permission -> permission.permits(null)))
                .isFalse();
    }

    @Test
    void shouldGiveOnlyTheOwnerEveryLocationAndOnlyOwnersAndManagersPersonalDetails() {
        assertThat(Arrays.stream(StaffRole.values()).filter(StaffRole::everyLocation))
                .containsExactly(StaffRole.OWNER);
        assertThat(Arrays.stream(StaffRole.values()).filter(StaffRole::seesPersonalDetails))
                .containsExactly(StaffRole.OWNER, StaffRole.MANAGER);
    }

    @Test
    void shouldNameAuthoritiesAfterTheRole() {
        assertThat(StaffPermission.ORDER_DISPATCH.authorities())
                .containsExactly("STAFF_FRONT_DESK", "STAFF_MANAGER", "STAFF_OWNER");
    }
}
