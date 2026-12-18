package com.bjjeire.api.dashboard;

import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardDrilldownDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.GymDashboardDto;

/** The today screen and the lists behind its figures. */
public interface GymDashboardService {
    /**
     * @param locationId one location, or null for every location the caller reaches
     * @return the figures; money ones only for roles with {@code MONEY_FIGURES}
     */
    GymDashboardDto dashboard(String locationId);

    /**
     * @param key a catalogue metric
     * @param locationId one location, or null for every location the caller reaches
     * @param currency money figures: only that currency's payments
     * @param previous money figures: last month instead of this month
     * @return the records the figure counts. An unknown metric, or one whose feature is off, is 404
     */
    DashboardDrilldownDto drilldown(String key, String locationId, String currency, boolean previous);
}
