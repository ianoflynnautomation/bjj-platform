package com.bjjeire.api.forecast;

import com.bjjeire.api.forecast.ForecastDtos.ForecastBasisDto;
import com.bjjeire.api.forecast.ForecastDtos.ForecastSeriesDto;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A forecast as it was made (spec 010 slice S11): one a day for each set of locations, replaced when it is read again
 * that day. What-ifs are never kept. Kept so the forecast can be compared with what came in, and so the slice S13 agent
 * can say why it moved.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Forecast.ENTITY_NAME)
public class Forecast {
    public static final String ENTITY_NAME = "forecasts";

    @Id
    private String id;

    private LocalDate madeOn;

    /** The sorted location ids joined with commas: with {@code madeOn}, the key. */
    private String locationKey;

    @Builder.Default
    private List<String> locationIds = new ArrayList<>();

    private String throughMonth;
    private int historyMonths;
    private boolean uncertain;
    private ForecastBasisDto basis;

    @Builder.Default
    private List<ForecastSeriesDto> totals = new ArrayList<>();

    private Instant madeAt;
}
