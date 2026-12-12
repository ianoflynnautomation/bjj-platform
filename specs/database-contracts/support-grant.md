# Database contract: SupportGrant

An owner's time-limited grant of support access to an operator (spec 007 slice 5, FR-006, [ADR-0024](../../docs/adr/0024-per-tenant-staff-issuer.md)). In 007 the owner mails the operator a one-time support link; from sub-record 008 the control plane requests grants instead. While a grant lasts the operator can do everything an owner can do, except grant or end support access.

**Collection**: `SupportGrant`
**Java**: `com.bjjeire.api.staff.SupportGrant`
**Seeder**: none.

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | the access token's `grant` claim |
| `operatorEmail` | `operatorEmail` | string | lower case, at most 254 |
| `reason` | `reason` | string | 1–200 |
| `grantedBy` | `grantedBy` | ObjectId string | the owner's `StaffLogin` id |
| `startsAt` | `startsAt` | Instant | when the owner granted it |
| `endsAt` | `endsAt` | Instant | at most `startsAt` + 8 hours (`hours` 1–8 on the request) |
| `endedAt` | `endedAt` | Instant \| null | the owner ended it early. Ending an ended grant is 409 |
| `createdAt` | `createdAt` | Instant | |

A grant is live while `endedAt` is null and the clock is before `endsAt`. Every request made under it is written to `AuditLog` with `supportGrantId` (action `SupportRequest`, entity type the method and path), and every write it makes carries the grant id too. The owner reads them at `GET /api/v1/staff/admin/support-grant/{id}/action`.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ix_support_grant_startsAt` | `startsAt` | the owner's list, newest first |
