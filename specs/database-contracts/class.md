# Database contract: classes

A weekly class at one location (spec 010 slice S2). The session sweep reads this document. A one-off change does not write it.

**Collection**: `classes`
**Java**: `com.bjjeire.api.timetable.TimetableClass`
**Seeder**: test dataset only, `seeder/data-test/classes/`. Sessions are not seeded.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `locationId` | `locationId` | string | |
| `name` | `name` | string | |
| `discipline` | `discipline` | enum | `gi`, `no-gi`, `kids`, `open mat`, `other` |
| `coachIds` | `coachIds` | string[] | Staff login ids |
| `weekday` | `weekday` | int | ISO-8601, Monday 1 through Sunday 7 |
| `startsAt` | `startsAt` | string | Local time `HH:mm` in the location's zone |
| `durationMinutes` | `durationMinutes` | int | Greater than 0 |
| `capacity` | `capacity` | int \| absent | Absent when the class is not capped |
| `usualSize` | `usualSize` | int \| absent | 1 to 500. How many usually come, for a class with no capacity: attendance analytics measures fill against it (slice S10). Ignored while `capacity` is set |
| `booking` | `booking` | enum | `off`, `optional`, `required` |
| `active` | `active` | boolean | An inactive class is not given new sessions |
| `version` | `version` | long | Starts at 0 |

## Indexes

None beyond `_id`. Sessions carry the lookup index.
