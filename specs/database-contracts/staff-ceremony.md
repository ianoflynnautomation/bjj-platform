# Database contract: StaffCeremony

A WebAuthn challenge between its two requests (spec 007 slice 5, research R9). The API is a stateless resource server, so what verifying the answer needs (the challenge and, for registration, the user handle) is kept here, not in an HTTP session. The API rebuilds the rest of the options from settings.

**Collection**: `StaffCeremony`
**Java**: `com.bjjeire.api.staff.StaffCeremony`
**Seeder**: none.

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | the `ceremonyId` the client sends back |
| `purpose` | `purpose` | enum | `REGISTER` \| `AUTHENTICATE` |
| `staffLoginId` | `staffLoginId` | ObjectId string \| null | `REGISTER` only |
| `challenge` | `challenge` | string | the challenge the options carried, base64url |
| `userHandle` | `userHandle` | string \| null | the login's user handle, base64url; `REGISTER` only |
| `expiresAt` | `expiresAt` | Instant | 5 minutes. TTL (`ttl_staff_ceremony_expiresAt`) |

A ceremony is deleted when it is used, whether the answer verifies or not. An expired, used or unknown ceremony is 401 for sign-in and 400 for registration.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ttl_staff_ceremony_expiresAt` | `expiresAt` | TTL, expire at the stored date |
