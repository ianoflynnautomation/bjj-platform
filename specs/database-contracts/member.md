# Database contract: members

One person who trains, including a child (spec 010 slice S2, `#9210`). A child is any member under 18 on today's date. Erasure blanks personal fields, sets `state` to `deleted` and keeps the id.

**Collection**: `members`
**Java**: `com.bjjeire.api.member.Member`
**Seeder**: test dataset only, `seeder/data-test/members/`. Pruned with the test dataset, because acceptance creates its own member through the API.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex. Kept after erasure |
| `athleteId` | `athleteId` | string \| absent | Platform identity. Unique when present |
| `name` | `name` | string | Blanked on erasure |
| `email` | `email` | string \| absent | Optional. Unique when present. Stored lower-case. Absent, not null, when the member has none, so the unique index does not reserve an empty address |
| `phone` | `phone` | string \| absent | Blanked on erasure |
| `dateOfBirth` | `dateOfBirth` | date \| absent | Blanked on erasure. Required when `email` is absent |
| `identityKey` | `identityKey` | string \| absent | Set only when `email` is absent: the normalised name, a `|`, and the date of birth. Unique when present. Unset on erasure |
| `homeLocationId` | `homeLocationId` | string | An open location |
| `payerId` | `payerId` | string \| absent | The payer who pays for this member |
| `guardianIds` | `guardianIds` | string[] | Member ids of guardians. Either parent in a split family can book |
| `waiver` | `waiver` | object \| absent | `{version, signedAt, signedBy}` |
| `insightsOptOut` | `insightsOptOut` | boolean | Default `false`. The member sets it at `PUT /api/v1/me/insights-opt-out` (spec 010 slice S12, FR-086a). The next nightly run leaves them out of labels and drafted messages ([member-health.md](member-health.md)) |
| `state` | `state` | enum | `active`, `inactive`, `deleted` |
| `createdAt` | `createdAt` | instant | |
| `version` | `version` | long | Starts at 0 |

`state` is `active`, `inactive` or `deleted`. Lists omit `deleted`. A read by id still returns the erased shell.

## Indexes

Declared in `config/MongoIndexInitializer`.

- `ux_members_email` is a partial unique index on `email` where the value is a string (`$type: "string"`). A stored null is not indexed, so it does not reserve the address. `$ne: null` is not a legal partial-index filter.
- `ux_members_identity` is a partial unique index on `identityKey` where the value is a string.
- `ux_members_athlete` is a partial unique index on `athleteId` where the value is a string.
- `ix_members_location_state_created` on (`homeLocationId`, `state`, `createdAt`), for the dashboard's active and new members (spec 010 slice S5, [metric-rollup.md](metric-rollup.md)).
