package com.bjjeire.api.staff;

import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffMeDto;
import com.bjjeire.api.staff.StaffDtos.StaffPasskeyDto;
import tools.jackson.databind.JsonNode;

/** The signed-in staff member's own login and devices. */
public interface StaffMeService {
    StaffMeDto me();

    /** 403 under support access: an operator has no login to register a device on. */
    PasskeyOptionsDto registrationOptions();

    /** 400 when the ceremony is unknown, used or expired, or the answer does not verify. */
    StaffPasskeyDto registerPasskey(String ceremonyId, JsonNode credential, String label);

    boolean removePasskey(String passkeyId);
}
