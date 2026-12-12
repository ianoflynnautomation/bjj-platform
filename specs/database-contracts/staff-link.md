# Database contract: StaffLink

A one-time link mailed to a staff member or an operator (spec 007 slice 5, research R9). The token is 256 random bits, sent only in the mail, and stored only as its SHA-256.

**Collection**: `StaffLink`
**Java**: `com.bjjeire.api.staff.StaffLink`
**Seeder**: none.

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `purpose` | `purpose` | enum | `INVITE` (7 days), `SIGN_IN` (15 minutes), `SUPPORT` (until the grant ends) |
| `staffLoginId` | `staffLoginId` | ObjectId string \| null | `INVITE` and `SIGN_IN` |
| `supportGrantId` | `supportGrantId` | ObjectId string \| null | `SUPPORT` |
| `tokenHash` | `tokenHash` | hex string | SHA-256 of the token. Unique (`ux_staff_link_token`) |
| `expiresAt` | `expiresAt` | Instant | TTL (`ttl_staff_link_expiresAt`) |
| `usedAt` | `usedAt` | Instant \| null | set once, atomically, on redemption. A used, expired or unknown token is 401 `urn:bjjeire:unauthorized` |
| `createdAt` | `createdAt` | Instant | |

A new invitation for a login deletes that login's unused `INVITE` links.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ux_staff_link_token` | `tokenHash` | unique |
| `ttl_staff_link_expiresAt` | `expiresAt` | TTL, expire at the stored date |
