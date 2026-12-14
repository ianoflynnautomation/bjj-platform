package com.bjjeire.api.timetable;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The public week of classes at one location. */
@RestController
@RequestMapping(ApiRoutes.TIMETABLE)
public class TimetableController {
    private final TimetableService timetable;

    /** @param timetable sessions */
    public TimetableController(TimetableService timetable) {
        this.timetable = timetable;
    }

    /**
     * @param locationId the location
     * @param from the first day in that location's zone, or today
     * @return scheduled sessions that week
     */
    @GetMapping
    @AiTool(kind = "read", summary = "Read a location's timetable for a week")
    public List<ClassSessionDto> week(
            @RequestParam @ValidObjectId String locationId, @RequestParam(required = false) LocalDate from) {
        return timetable.week(locationId, from);
    }
}
