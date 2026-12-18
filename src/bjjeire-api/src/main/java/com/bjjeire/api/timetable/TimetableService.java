package com.bjjeire.api.timetable;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import java.time.LocalDate;
import java.util.List;

/** Classes, sessions and the public week. */
public interface TimetableService {
    /** @return the class, with sessions generated when it is active */
    TimetableClassDto createClass(SaveClassCommand command);

    /** @return the replaced class */
    TimetableClassDto updateClass(String id, SaveClassCommand command);

    /** @return classes at locations the caller may see */
    PagedResponse<TimetableClassDto> classes(PaginationRequest page);

    /** @return one session after a one-off edit */
    ClassSessionDto updateSession(String id, UpdateSessionCommand command);

    /** @return sessions in a week for admin */
    List<ClassSessionDto> adminSessions(String locationId, LocalDate from);

    /** Cancels a session and publishes its id. */
    ClassSessionDto cancelSession(String id, long version);

    /** @return the public week, cached */
    List<ClassSessionDto> week(String locationId, LocalDate from);

    /**
     * Takes one place while the session is scheduled and not full, in one atomic update.
     *
     * @return whether this caller took the place
     */
    boolean reservePlace(String sessionId);

    /** Gives back one place a booking held. */
    void releasePlace(String sessionId);
}
