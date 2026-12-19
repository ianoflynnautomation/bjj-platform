package com.bjjeire.api.common;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * What a staff role may do (spec 007 FR-001a). The security configuration maps each admin route family to one of these,
 * so this table is the one place the role rules live. Anything a role is not listed for is refused.
 */
public enum StaffPermission {
    /** Read competitions as the organiser does, drafts included, and their results. */
    COMPETITION_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH),
    /** Create, edit, publish, finish and cancel competitions. */
    COMPETITION_EDIT(StaffRole.OWNER, StaffRole.MANAGER),
    /** Read sign-up lists and their CSV. Personal details follow FR-001b. */
    SIGN_UP_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH, StaffRole.FRONT_DESK),
    /** Move a sign-up, or cancel it with or without a refund. */
    SIGN_UP_MANAGE(StaffRole.OWNER, StaffRole.MANAGER),
    /** Record or clear a division's result, and merge team names. */
    RESULT_RECORD(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH),
    /** Products, stock and photos. */
    SHOP_MANAGE(StaffRole.OWNER, StaffRole.MANAGER),
    /** Read orders and their CSV. Personal details follow FR-001b. */
    ORDER_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Mark an order dispatched. */
    ORDER_DISPATCH(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Refund an order. */
    REFUND(StaffRole.OWNER, StaffRole.MANAGER),
    /** The order summary, the shop dashboard and the competition summary. */
    MONEY_FIGURES(StaffRole.OWNER, StaffRole.MANAGER),
    /** List locations: a manager sees their own. */
    LOCATION_VIEW(StaffRole.OWNER, StaffRole.MANAGER),
    /** Staff, locations, accounts, organisation and shop settings, and payment accounts. */
    ORGANISATION_MANAGE(StaffRole.OWNER),
    /** Read members. Personal details follow FR-001b. */
    MEMBER_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH, StaffRole.FRONT_DESK),
    /** Add and edit members, memberships and payers, and erase a member. */
    MEMBER_MANAGE(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Record a hand payment while Billing is off. */
    PAYMENT_RECORD(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Add and edit plans. */
    PLAN_MANAGE(StaffRole.OWNER, StaffRole.MANAGER),
    /** Add and edit classes and sessions. */
    TIMETABLE_MANAGE(StaffRole.OWNER, StaffRole.MANAGER),
    /** Check a member in, take the roll, and override a refusal. */
    ATTENDANCE_RECORD(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH, StaffRole.FRONT_DESK),
    /** Belt systems, requirements, the curriculum, and a rank brought from another system. */
    BELT_SETUP(StaffRole.OWNER),
    /** Read the readiness list, record a promotion, and sign off a technique. */
    BELT_PROMOTE(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH),
    /** Read class lists with their bookings and trials, and cancel a booking for a member. */
    BOOKING_MANAGE(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Sell at the front desk: start a sale, take cash or a card on a reader, cancel it, and mail its receipt. */
    POS_SELL(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.FRONT_DESK),
    /** Read a till day's totals and close it with the cash counted. */
    TILL_CLOSE(StaffRole.OWNER, StaffRole.MANAGER),
    /** Read the today screen and the lists behind its figures. Money figures also need {@link #MONEY_FIGURES}. */
    DASHBOARD_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH, StaffRole.FRONT_DESK),
    /**
     * Reports, their lists, export and schedules, and attendance analytics. Revenue also needs {@link #MONEY_FIGURES}.
     */
    REPORT_VIEW(StaffRole.OWNER, StaffRole.MANAGER),
    /**
     * Member insights: members' health labels with their reasons, the drafted message and the look-back, and the
     * members drifting figure on the today screen (spec 010 slice S12). Never the front desk, never the member.
     */
    INSIGHTS_VIEW(StaffRole.OWNER, StaffRole.MANAGER, StaffRole.COACH);

    private final Set<StaffRole> roles;

    StaffPermission(StaffRole... roles) {
        this.roles = Set.copyOf(EnumSet.copyOf(Arrays.asList(roles)));
    }

    /** The roles this permission is granted to. */
    public Set<StaffRole> roles() {
        return roles;
    }

    /** Whether {@code role} has this permission. */
    public boolean permits(StaffRole role) {
        return role != null && roles.contains(role);
    }

    /** The authorities a caller must hold one of, for {@code hasAnyAuthority}. */
    public String[] authorities() {
        return roles.stream().map(StaffRole::authority).sorted().toArray(String[]::new);
    }
}
