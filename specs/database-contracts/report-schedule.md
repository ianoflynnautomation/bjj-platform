# Database contract: reportSchedules

A saved report that is mailed to staff on a weekly or monthly day (spec 010 slice S10, research R12). Each recipient's own role and locations are applied when it is sent, not when it is saved.

**Collection**: `reportSchedules`
**Java**: `com.bjjeire.api.report.ReportSchedule`
**Seeder**: none. Owners and managers write it through the API.
**API contract**: [../stc/insights/contract.yaml](../stc/insights/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `name` | `name` | string | 1 to 80 characters |
| `report` | `report` | enum | `revenue`, `retention`, `attendance` |
| `dimension` | `dimension` | enum \| absent | Revenue only: `plan`, `location`, `item`, `method` |
| `locationIds` | `locationIds` | string[] | Empty means every location each recipient works at |
| `recipientStaffIds` | `recipientStaffIds` | string[] | 1 to 20 staff login ids |
| `cadence` | `cadence` | enum | `weekly`, `monthly` |
| `day` | `day` | int | Weekly: ISO weekday, 1 Monday to 7 Sunday. Monthly: 1 to 28 |
| `lastSentPeriod` | `lastSentPeriod` | string \| absent | The last period sent: the Monday of the week (`2026-05-25`) or the month (`2026-05`). The sweep claims a period by setting it, so a period is sent once |
| `createdBy` | `createdBy` | string | Staff login id |
| `createdAt` | `createdAt` | instant | |
| `version` | `version` | long | Starts at 0 |

## Writers

- `POST /api/v1/report/admin/schedule` inserts; `DELETE /api/v1/report/admin/schedule/{id}` removes.
- `ReportScheduleSweep`, daily at 06:00 UTC, one copy at a time (ShedLock `reportScheduleSweep`), sets `lastSentPeriod` with a conditional update before it mails.

## Indexes

None beyond `_id`. An organisation holds a handful of schedules, read whole.
