# Database contract: memberCodes

The hash of a member's printable code (spec 010 slice S3, `#9220`). The code is recomputed from the member and a generation. This document only proves the generation is still current. The rotating app code is computed for a 30-second window and is not stored.

**Collection**: `memberCodes`
**Java**: `com.bjjeire.api.attendance.MemberCode`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | Unique |
| `staticCodeHash` | `staticCodeHash` | string | SHA-256 hex of the current printable code. Unique |
| `generation` | `generation` | int | Starts at 1. A replacement code uses the next generation |
| `revokedAt` | `revokedAt` | instant \| absent | Set when the printable code is revoked. A revoked code is not accepted |

## Indexes

`ux_member_codes_member` unique on `memberId`.

`ux_member_codes_hash` unique on `staticCodeHash`.
