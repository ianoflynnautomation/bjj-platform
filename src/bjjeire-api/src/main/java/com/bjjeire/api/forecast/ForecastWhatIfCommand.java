package com.bjjeire.api.forecast;

import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.organisation.ValidCurrency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

/**
 * Changes to try against the forecast (spec 010 slice S11, #9312). Nothing is saved, and billing is untouched. Each
 * percentage is a change: 10 is ten per cent more, -50 half as many.
 *
 * @param locationIds the locations, as the forecast's {@code locationId}; empty means every one the caller works at
 * @param pricePercent prices from next month, -50 to 100; absent is 0
 * @param joinersPercent joiners each month, -100 to 200; absent is 0
 * @param cancellationsPercent the cancellation rates, -100 to 200; absent is 0
 * @param newLocation a location opening; absent is none
 */
public record ForecastWhatIfCommand(
        List<@ValidObjectId String> locationIds,
        @Min(-50) @Max(100) Integer pricePercent,
        @Min(-100) @Max(200) Integer joinersPercent,
        @Min(-100) @Max(200) Integer cancellationsPercent,
        @Valid NewLocationWhatIf newLocation) {

    /**
     * @param opensIn its first month, {@code yyyy-MM}
     * @param joinersPerMonth members it adds each month, 1 to 1000
     * @param monthlyPrice what each pays a month, in minor units
     * @param currency ISO 4217 with two decimal places, as a location's
     */
    public record NewLocationWhatIf(
            @NotBlank @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])")
            String opensIn,

            @NotNull @Min(1) @Max(1000) Integer joinersPerMonth,
            @NotNull @Min(0) @Max(10_000_000) Integer monthlyPrice,
            @NotBlank @ValidCurrency String currency) {}
}
