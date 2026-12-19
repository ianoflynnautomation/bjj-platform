package com.bjjeire.api.report;

import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.common.StaffRole;
import java.util.Set;

/**
 * Who a report is for: the caller of a request, or a schedule's recipient at send time.
 *
 * @param role their role now
 * @param locationIds the locations they work at; ignored for a role that reaches every location
 */
record ReportScope(StaffRole role, Set<String> locationIds) {
    ReportScope {
        locationIds = locationIds == null ? Set.of() : Set.copyOf(locationIds);
    }

    boolean readsReports() {
        return StaffPermission.REPORT_VIEW.permits(role);
    }

    boolean seesMoney() {
        return StaffPermission.MONEY_FIGURES.permits(role);
    }

    boolean reaches(String locationId) {
        return role != null && (role.everyLocation() || locationIds.contains(locationId));
    }
}
