package com.bjjeire.api.membership;

/**
 * Which membership moves are legal (spec 010 slice S2). A caller passes the plan kind because only a fixed term or a
 * class pack may end.
 */
public final class MembershipTransitions {
    private MembershipTransitions() {}

    /**
     * @param from the state the membership is in
     * @param to the state the caller asked for
     * @param planKind the plan's kind, one of the membership-plan wire values
     * @return whether that move is legal
     */
    public static boolean allowed(String from, String to, String planKind) {
        if (from == null || to == null) {
            return false;
        }
        return switch (from) {
            case Membership.TRIAL -> Membership.ACTIVE.equals(to) || Membership.CANCELLED.equals(to);
            case Membership.ACTIVE -> activeMove(to, planKind);
            case Membership.FROZEN -> Membership.ACTIVE.equals(to);
            case Membership.PAST_DUE -> Membership.ACTIVE.equals(to) || Membership.CANCELLED.equals(to);
            case Membership.CANCELLING -> Membership.CANCELLED.equals(to);
            default -> false;
        };
    }

    private static boolean activeMove(String to, String planKind) {
        if (Membership.FROZEN.equals(to)
                || Membership.PAST_DUE.equals(to)
                || Membership.CANCELLING.equals(to)
                || Membership.CANCELLED.equals(to)) {
            return true;
        }
        return Membership.ENDED.equals(to) && ends(planKind);
    }

    private static boolean ends(String planKind) {
        return MembershipPlan.FIXED_TERM.equals(planKind) || MembershipPlan.CLASS_PACK.equals(planKind);
    }
}
