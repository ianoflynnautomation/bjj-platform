package com.bjjeire.api.forecast;

import com.bjjeire.api.forecast.ForecastDtos.ForecastDto;
import java.util.List;

/** Revenue expected to the financial year end (spec 010 slice S11), for the current caller's locations. */
public interface ForecastService {
    /**
     * Makes today's forecast and keeps it.
     *
     * @param locationIds the locations; empty means every open location the caller works at
     * @return the forecast. 404 with Billing off everywhere in scope
     */
    ForecastDto forecast(List<String> locationIds);

    /**
     * @param command the changes to try
     * @return the forecast with the same totals under the changes beside it; nothing is kept
     */
    ForecastDto whatIf(ForecastWhatIfCommand command);
}
