# Database contract: StaffSession

One refresh token of a staff or support session (spec 007 slice 5, research R9). The token travels only in the `HttpOnly`, `Secure`, `SameSite=Strict` cookie `bjj_staff_refresh`, path `/api/v1/staff/session`, and is stored only as its SHA-256.

**Collection**: `StaffSession`
**Java**: `com.bjjeire.api.staff.StaffSession`
**Seeder**: none.

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `family` | `family` | string | a random id shared by every token of one sign-in |
| `staffLoginId` | `staffLoginId` | ObjectId string \| null | a staff session |
| `supportGrantId` | `supportGrantId` | ObjectId string \| null | a support session |
| `refreshTokenHash` | `refreshTokenHash` | hex string | unique (`ux_staff_session_token`) |
| `expiresAt` | `expiresAt` | Instant | 12 hours after sign-in for staff; the grant's end for support. TTL (`ttl_staff_session_expiresAt`). Rotation keeps the family's end |
| `rotatedAt` | `rotatedAt` | Instant \| null | set when the token is exchanged for the next one |
| `revokedAt` | `revokedAt` | Instant \| null | sign-out, removal of the login, or reuse |
| `createdAt` | `createdAt` | Instant | |

Presenting a token that was already rotated revokes every token of its family (reuse detection): the session ends and the caller must sign in again.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ux_staff_session_token` | `refreshTokenHash` | unique |
| `ix_staff_session_family` | `family` | |
| `ttl_staff_session_expiresAt` | `expiresAt` | TTL, expire at the stored date |
