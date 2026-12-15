# Database contract: attendance

One member present once (spec 010 slice S3, `#9220`). A class records at most one row for a member and a session. A second check-in of that pair keeps the first row. The same `opId` again changes nothing.

**Collection**: `attendance`
**Java**: `com.bjjeire.api.attendance.Attendance`
**Seeder**: test dataset only, `seeder/data-test/attendance/`.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | |
| `sessionId` | `sessionId` | string \| absent | Absent for an entry that is not a class |
| `locationId` | `locationId` | string | |
| `at` | `at` | instant | When the member was recorded present |
| `sessionDate` | `sessionDate` | date | The local date of `at` at the location. Indexes read this |
| `method` | `method` | enum | `kiosk`, `code`, `app`, `rollCall`, `frontDesk` |
| `opId` | `opId` | string | The caller's idempotency id. Unique |
| `override` | `override` | object \| absent | `{by, reason}` when staff let someone in after a refusal. `by` is the staff login id |

`method` is `kiosk` for a rotating code on the tablet, `code` for a printable code on the tablet, `app` for the member's own check-in, `rollCall` for a coach marking the class, and `frontDesk` for a staff override.

A non-class entry is written only when the owner has chosen to count entries as attendance. That choice lives on [access-settings.md](access-settings.md) and defaults to off.

## Indexes

`ux_attendance_op` unique on `opId`.

`ux_attendance_member_session` unique on (`memberId`, `sessionId`) where `sessionId` is a string.

`ix_attendance_location_date` on (`locationId`, `sessionDate`).

`ix_attendance_member_date` on (`memberId`, `sessionDate`).
