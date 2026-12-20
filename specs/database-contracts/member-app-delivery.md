# Database contract: member-app deliveries

One notice the members' app has already handed on (spec 010 slice S8, `#9272`). The id makes a redelivered event a no-op (ADR-0017).

**Collection**: `memberAppDeliveries`
**Java**: `com.bjjeire.api.memberapp.MemberAppDelivery`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | `kind:sourceId`, for example `booking:` and the booking id. Unique because it is the document id |
| `at` | `at` | date | When the notice was claimed |

## Indexes

The document id is the only key. A second insert of the same id sends nothing.

The claim is written only while `MemberApp` is on at the location. Kinds are `booking`, `waitlist`, `payment` and `promotion`.
