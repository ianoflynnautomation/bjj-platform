package com.bjjeire.api.dashboard;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.dashboard.GymDashboardDtos.DashboardDrilldownDto;
import com.bjjeire.api.dashboard.GymDashboardDtos.GymDashboardDto;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The today screen (spec 010 slice S5) and the list behind each figure. Every staff role reads it; managers and coaches
 * see their own locations, and only roles with {@code MONEY_FIGURES} see money (FR-089).
 */
@RestController
@RequestMapping(ApiRoutes.DASHBOARD + "/admin")
@Profile("!seeder")
public class GymDashboardAdminController {
    private final GymDashboardService dashboard;

    /** @param dashboard the today screen */
    public GymDashboardAdminController(GymDashboardService dashboard) {
        this.dashboard = dashboard;
    }

    /**
     * @param locationId one location; without it, every location the caller reaches
     * @return today's figures. A figure whose feature is off at every location in scope is absent
     */
    @GetMapping
    @AiTool(kind = "read", summary = "Show where the gym stands today")
    public GymDashboardDto dashboard(@RequestParam(required = false) @ValidObjectId String locationId) {
        return dashboard.dashboard(locationId);
    }

    /**
     * @param key a figure's key, such as {@code activeMembers} or {@code revenue}
     * @param locationId one location; without it, every location the caller reaches
     * @param currency money figures: only that currency
     * @param previous money figures: last month's records instead of this month's
     * @return the records the figure counts; their count, or for revenue their sum, is the figure. 404 for an unknown
     *     figure or one whose feature is off; 403 for a money figure without {@code MONEY_FIGURES}
     */
    @GetMapping("/figure/{key}")
    @AiTool(kind = "read", summary = "List the records behind a dashboard figure")
    public DashboardDrilldownDto figure(
            @PathVariable String key,
            @RequestParam(required = false) @ValidObjectId String locationId,
            @RequestParam(required = false) String currency,
            @RequestParam(defaultValue = "false") boolean previous) {
        return dashboard.drilldown(key, locationId, currency, previous);
    }
}
