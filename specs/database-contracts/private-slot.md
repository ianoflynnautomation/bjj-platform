# Database contract: privateSlots

A time a coach offers for a private lesson (spec 010 slice S7, `#9243`).

**Collection**: `privateSlots`
**Java**: `com.bjjeire.api.booking.PrivateSlot`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | ObjectId hex |
| `coachId` | `coachId` | string | The coach's staff login id |
| `locationId` | `locationId` | string | |
| `startsAt` | `startsAt` | date | In the future when offered |
| `durationMinutes` | `durationMinutes` | int | 15 to 480 |
| `price` | `price` | int | Minor units; 0 for a free lesson |
| `currency` | `currency` | string | The location's currency when offered |
| `state` | `state` | string | `open`, `booked`. Moves to `booked` once, by a conditional update; back to `open` only when staff cancel the booking. The design record's `held` is not used: a booked lesson is held from the moment it is booked |
| `bookingId` | `bookingId` | string | While `booked` |
| `version` | `version` | long | Starts at 0 |

## Indexes

| Name | Keys |
|---|---|
| `ix_private_slots_location_state_starts` | `locationId`, `state`, `startsAt` |
| `ix_private_slots_coach_starts` | `coachId`, `startsAt` |
