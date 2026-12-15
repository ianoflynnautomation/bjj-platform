package com.bjjeire.api.access;

import com.bjjeire.api.access.AccessDtos.AccessEventDto;
import com.bjjeire.api.access.AccessDtos.AccessSettingsDto;
import com.bjjeire.api.access.AccessDtos.UpdateAccessSettingsCommand;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;

/** The access log and the owner's entry policy. Check-in writes the log itself. */
public interface AccessService {
    /** Newest first, at the locations the caller works at. */
    PagedResponse<AccessEventDto> log(PaginationRequest page, String locationId);

    /** The saved policy, or the defaults when none has been saved. */
    AccessSettingsDto settings();

    /** Replaces the policy. A stale version is refused. */
    AccessSettingsDto update(UpdateAccessSettingsCommand command);
}
