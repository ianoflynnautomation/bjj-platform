package com.bjjeire.api.forecast;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.forecast.ForecastDtos.ForecastDto;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Revenue to the financial year end (spec 010 slice S11). An owner, or a manager for their locations. */
@RestController
@RequestMapping(ApiRoutes.FORECAST + "/admin")
@Profile("!seeder")
public class ForecastAdminController {
    private final ForecastService forecasts;

    /** @param forecasts the forecasts */
    public ForecastAdminController(ForecastService forecasts) {
        this.forecasts = forecasts;
    }

    /**
     * @param locationId repeatable; without it, every open location the caller works at
     * @return revenue expected each month to the financial year end, with its range and basis
     */
    @GetMapping
    @Operation(
            summary = "Forecast revenue to the financial year end",
            description = "Each month from this one to the organisation's financial year end, with a low and high range"
                    + " and what it is based on. In the year's last month it runs to the end of the next year, marked."
                    + " Under three months of billing history it is renewals only, and uncertain. A location with no"
                    + " billing before this month is shown on its own. Today's forecast is kept.")
    @AiTool(kind = "read", summary = "Forecast revenue by month to the financial year end")
    public ForecastDto forecast(@RequestParam(required = false) List<@ValidObjectId String> locationId) {
        return forecasts.forecast(locationId);
    }

    /**
     * @param command the changes to try
     * @return the forecast with the changed totals beside it
     */
    @PostMapping
    @Operation(
            summary = "Try changes against the forecast",
            description = "A price change, more or fewer joiners, more or fewer cancellations, or a new location. The"
                    + " answer holds the base forecast and the changed totals beside it. Nothing is saved, and"
                    + " invoices, memberships and plans are untouched, so it is safe to repeat.")
    @AiTool(kind = "read", summary = "Try a price, joiner, cancellation or new-location change against the forecast")
    public ForecastDto whatIf(@RequestBody @Valid ForecastWhatIfCommand command) {
        return forecasts.whatIf(command);
    }
}
