package com.bjjeire.api.common;

import java.util.Optional;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Who the current staff caller is, as their login stands now, not as their token was issued (spec 007 FR-005). Read by
 * the location guard and by the mappers that blank personal details (FR-001b).
 *
 * @param subject the token's subject: a staff login id, or {@code support:} and the grant id
 * @param role the current role; a support caller is an owner (FR-006)
 * @param locationIds the locations the caller may see; empty for an owner, who sees every location
 * @param staffLoginId the login id, null under support access
 * @param supportGrantId the grant id under support access, else null
 */
public record StaffAccess(
        String subject, StaffRole role, Set<String> locationIds, String staffLoginId, String supportGrantId) {
    public StaffAccess {
        locationIds = locationIds == null ? Set.of() : Set.copyOf(locationIds);
    }

    /** Whether the caller sees every location: an owner, or an operator acting as one. Never an empty list. */
    public boolean everyLocation() {
        return role.everyLocation();
    }

    /** Whether the caller may act on a record at {@code locationId}. A record with no location needs every location. */
    public boolean canReach(String locationId) {
        return everyLocation() || locationId != null && locationIds.contains(locationId);
    }

    /** Whether the caller is an operator under a support grant. */
    public boolean support() {
        return supportGrantId != null;
    }

    /** Whether the caller may see athletes' personal details and the money of a sign-up or an order (FR-001b). */
    public boolean seesPersonalDetails() {
        return role.seesPersonalDetails();
    }

    /** Whether the caller may see an order's delivery name, address and items: front desk posts orders (FR-001b). */
    public boolean seesDelivery() {
        return seesPersonalDetails() || role == StaffRole.FRONT_DESK;
    }

    /** The staff caller of this request, or empty for an athlete, a guest or a background job. */
    public static Optional<StaffAccess> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof Holder holder) {
            return Optional.of(holder.staffAccess());
        }
        return Optional.empty();
    }

    /** Implemented by the authentication a staff token becomes. */
    public interface Holder {
        StaffAccess staffAccess();
    }
}
