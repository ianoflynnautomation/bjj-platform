package com.bjjeire.api.staff;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.staff.StaffCommands.CreateSupportGrantCommand;
import com.bjjeire.api.staff.StaffDtos.SupportActionDto;
import com.bjjeire.api.staff.StaffDtos.SupportGrantDto;
import java.util.Optional;

/** An owner's support grants (spec 007 FR-006, #9106). */
public interface SupportGrantService {
    /** Newest first. */
    PagedResponse<SupportGrantDto> list(PaginationRequest pagination, String basePath);

    /** Grants access for 1 to 8 hours and mails the operator a support link. */
    SupportGrantDto create(CreateSupportGrantCommand command);

    /** Ends a grant now. 409 when it has already ended. */
    Optional<SupportGrantDto> end(String id);

    /** What was done under a grant, oldest first. Empty when the grant does not exist. */
    Optional<PagedResponse<SupportActionDto>> actions(String id, PaginationRequest pagination, String basePath);
}
