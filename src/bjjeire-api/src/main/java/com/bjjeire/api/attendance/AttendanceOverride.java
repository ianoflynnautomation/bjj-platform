package com.bjjeire.api.attendance;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A staff member let someone in after a refusal, and why. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AttendanceOverride {
    private String by;
    private String reason;
}
