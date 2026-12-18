# Database contract: classSessions

One occurrence of a class (spec 010 slice S2). Generated eight weeks ahead by a once-only sweep. A one-off change edits this document and not the class.

**Collection**: `classSessions`
**Java**: `com.bjjeire.api.timetable.ClassSession`
**Seeder**: none. The sweep creates them.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `classId` | `classId` | string | |
| `locationId` | `locationId` | string | Copied from the class |
| `startsAt` | `startsAt` | instant | UTC |
| `endsAt` | `endsAt` | instant | UTC |
| `coachIds` | `coachIds` | string[] | Copied from the class, then editable on this session |
| `capacity` | `capacity` | int \| absent | Copied from the class |
| `booked` | `booked` | int | Counter, conditional update. Starts at 0. A booking takes a place in one atomic update while the session is `scheduled` and, when `capacity` is set, `booked` is below it; a cancelled booked place gives one back, never below 0 (spec 010 slice S7) |
| `state` | `state` | enum | `scheduled`, `cancelled`, `done` |
| `version` | `version` | long | Starts at 0 |

`booked` is a counter, conditional update.

Cancelling a session publishes `ClassSessionCancelled` with the session id only.

## Indexes

Declared in `config/MongoIndexInitializer`.

- `ix_class_sessions_location_starts` on `(locationId, startsAt)`.
- `ux_class_sessions_class_starts` is unique on `(classId, startsAt)`, so the sweep writes each occurrence once.
