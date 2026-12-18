# Database contract: bookingRules

One location's booking rules (spec 010 slice S7, `#9241`, `#9242`, `#9244`). A location with no document uses the defaults below (research § Deferred).

**Collection**: `bookingRules`
**Java**: `com.bjjeire.api.booking.BookingRules`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | The location id |
| `cancelWindowHours` | `cancelWindowHours` | int | 0 to 168. A cancel at or after this many hours before class is late. Default 12 |
| `lateRule` | `lateRule` | string | `none`, `useCredit`, `fee`. Default `none` |
| `lateFee` | `lateFee` | int | Minor units in the location's currency, for `fee`. Default 0 |
| `waitlistCutOffHours` | `waitlistCutOffHours` | int | 0 to 168. No one is moved in from the waitlist this close to class. Default 2 |
| `trialLimit` | `trialLimit` | int | 1 to 20. Trials per email at the location. Default 1 |
| `version` | `version` | long | Starts at 0 |

## Indexes

None beyond `_id`.
