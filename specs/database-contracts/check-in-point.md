# Database contract: checkInPoints

A paired check-in tablet (spec 010 slice S3, `#9220`). The device token is returned once when the tablet is paired and is never stored. A revoked tablet is refused.

**Collection**: `checkInPoints`
**Java**: `com.bjjeire.api.attendance.CheckInPoint`
**Seeder**: test dataset only, `seeder/data-test/check-in-points/`. The seed stores a hash and no token.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `locationId` | `locationId` | string | The location this tablet checks people in at |
| `kind` | `kind` | enum | `kiosk` |
| `name` | `name` | string | The name the owner or manager gave the tablet |
| `deviceTokenHash` | `deviceTokenHash` | string | SHA-256 hex of the raw token |
| `tokenId` | `tokenId` | string | The token's `jti`. Unique |
| `pairedBy` | `pairedBy` | string | Staff login id |
| `revokedAt` | `revokedAt` | instant \| absent | Set when an owner or a manager revokes the tablet |

## Indexes

`ux_check_in_points_token` unique on `tokenId`.
