package com.bjjeire.api.staff;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.staff.StaffCommands.InviteStaffCommand;
import com.bjjeire.api.staff.StaffCommands.UpdateStaffCommand;
import com.bjjeire.api.staff.StaffDtos.StaffLoginDto;
import java.util.Optional;

/** The owner's staff management (spec 007 FR-001, FR-002, FR-005). */
public interface StaffAdminService {
    /** Invited and active logins, by name. Removed logins are not listed. */
    PagedResponse<StaffLoginDto> list(PaginationRequest pagination, String basePath);

    /** Invites a person, or restores a removed login under a new invitation (#9101). */
    StaffLoginDto invite(InviteStaffCommand command);

    /** Changes a login. 409 {@code last-owner} when it would leave no active owner (#9104, #9105). */
    Optional<StaffLoginDto> update(String id, UpdateStaffCommand command);

    /** Removes a login and ends its sessions. 409 {@code last-owner} for the only active owner. */
    boolean remove(String id);

    /** Mails a new invitation to a login that has not signed in yet; older invitations stop working. */
    Optional<StaffLoginDto> reinvite(String id);

    /** Removes one of a login's passkeys (a lost device). */
    boolean removePasskey(String id, String passkeyId);
}
