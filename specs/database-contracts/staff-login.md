# Database contract: StaffLogin

A person who runs the organisation: an owner, manager, coach or front desk (spec 007 slice 5, [ADR-0024](../../docs/adr/0024-per-tenant-staff-issuer.md)). The tenant API is the issuer of their tokens. No password is stored: a staff member signs in with a passkey ([staff-credential.md](staff-credential.md)) or an emailed one-time link ([staff-link.md](staff-link.md)).

**Collection**: `StaffLogin`
**Java**: `com.bjjeire.api.staff.StaffLogin`
**Seeder**: test dataset only, `seeder/data-test/staff-logins/` (`_template.json` documents the shape): one owner for every location, one manager and one front desk at `bbbbbbbbbbbbbbbbbbbbbbbb`, one coach at `cccccccccccccccccccccccc`. There is no production seed: the start-up move invites `bjj-platform.bootstrap.owner-email` as the first owner when no owner exists (`#9132`).
**API contract**: [../stc/platform/contract.yaml](../stc/platform/contract.yaml)
**Design record**: [../007-tenant-ready-app/data-model.md](../007-tenant-ready-app/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | the access token's `sub` |
| `email` | `email` | string | stored trimmed and lower case, at most 254. Unique (`ux_staff_email`). Inviting an email whose login was removed restores that login as `INVITED` with the new role; an `INVITED` or `ACTIVE` email is 409 `urn:bjjeire:conflict` |
| `displayName` | `displayName` | string | 1–80, stored trimmed |
| `role` | `role` | enum | `OWNER` \| `MANAGER` \| `COACH` \| `FRONT_DESK`; rights per spec FR-001a (`staff.StaffRole`) |
| `locationIds` | `locationIds` | ObjectId string[] | empty for `OWNER`, who has every location. At least one otherwise, each an existing location; a closed location may stay but a new one must be open. Duplicates are dropped |
| `state` | `state` | enum | `INVITED` (link sent, never redeemed), `ACTIVE`, `REMOVED`. Redeeming the invitation makes it `ACTIVE` |
| `securityVersion` | `securityVersion` | long | the token's `sv`. 0 on create, +1 on every change of role, locations or state (FR-005) |
| `userHandle` | `userHandle` | base64url string | the WebAuthn user handle, 32 random bytes, set on first passkey registration and never changed |
| `ownerGuard` | `ownerGuard` | long | internal. Every active owner's value is bumped inside the transaction that demotes or removes an owner, so two such changes at once conflict and one is retried (FR-002) |
| `version` | `version` | long | 0 on create, +1 on each owner edit. A stale version is 409, a missing one 400 |
| `createdAt` | `createdAt` | Instant | |
| `createdBy` | `createdBy` | string | the inviting owner's login id, or `BOOTSTRAP` |
| `removedAt` | `removedAt` | Instant \| null | set on removal, cleared when re-invited |

Invariant (FR-002): at least one `ACTIVE` `OWNER`. Demoting or removing the last one is 409 `urn:bjjeire:last-owner`. An `INVITED` owner does not count. Removal revokes every session of that login and keeps its passkeys and history; a removed login cannot sign in. Every write is in `AuditLog` with entity type `StaffLogin`.

## Indexes

Declared in `config/MongoIndexInitializer`:

| Name | Keys | Notes |
|---|---|---|
| `ux_staff_email` | `email` | unique |
| `ix_staff_role_state` | `role`, `state` | the last-owner count |
