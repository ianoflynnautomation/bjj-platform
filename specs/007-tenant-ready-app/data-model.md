# Data Model: Tenant-Ready App

**Spec**: [spec.md](spec.md) · **Research**: [research.md](research.md)

New documents live in the organisation's own database (ADR-0022). Each new collection gets a database contract in `specs/database-contracts/` in the slice that adds it, and is registered on `MongoIntegrationTest.resetPersistentState()`.

## New

### OrganisationSettings (`OrganisationSettings`, one document, id `organisation`) — slice 4

| Field | Type | Rules |
|---|---|---|
| `slug` | string | lower-case letters, digits and `-`, 3–40; immutable after creation |
| `name` | string | 1–80; shown in the header, titles, mails (FR-022, FR-024a). Placeholder "BJJ Éire" |
| `logoUrl`, `faviconUrl` | URL \| null | https only |
| `contactEmail` | email | |
| `paymentMode` | `CENTRAL` \| `PER_LOCATION` | default `CENTRAL`; switching needs owner confirmation (FR-017) |
| `stripeAccountId` | string \| null | `CENTRAL` mode's payee; set once Stripe reports charges enabled |
| `version` | long | optimistic lock |

### Location (`Location`) — slice 4

| Field | Type | Rules |
|---|---|---|
| `id` | ObjectId | |
| `name` | string | 1–80, unique per organisation (case-insensitive) |
| `address` | street, postcode, city, region, `country` (ISO 3166-1 alpha-2) | country required |
| `coordinates` | GeoJSON Point `[lng, lat]` \| null | |
| `timeZone` | IANA zone id | valid `ZoneId` |
| `currency` | ISO 4217, two decimal places | EUR at launch for BJJ Éire |
| `state` | `OPEN` \| `CLOSED` | closing refused while a competition is still to come or a paid order is unsent (FR-009) |
| `stripeAccountId` | string \| null | `PER_LOCATION` mode's payee (FR-015) |
| `closedAt` | instant \| null | |
| `version` | long | |

Index: `ux_location_name` (case-insensitive name).

### StaffLogin (`StaffLogin`) — slice 5

| Field | Type | Rules |
|---|---|---|
| `id` | ObjectId | the token's `sub` |
| `email` | string | lower-cased, unique (`ux_staff_email`) |
| `displayName` | string | 1–80 |
| `role` | `OWNER` \| `MANAGER` \| `COACH` \| `FRONT_DESK` | rights per spec FR-001a |
| `locationIds` | ObjectId[] | empty for `OWNER` (every location); at least one otherwise |
| `state` | `INVITED` \| `ACTIVE` \| `REMOVED` | |
| `securityVersion` | long | the token's `sv`; +1 on role, location or state change (FR-005) |
| `createdAt`, `createdBy`, `removedAt` | | audited |

Invariant: at least one `ACTIVE` `OWNER` at all times (FR-002), enforced by a guarded update.

### StaffCredential (`StaffCredential`) — slice 5

A registered passkey: `staffLoginId`, `credentialId` (unique), `publicKey` (COSE), `signCount`, `transports`, `label`, `createdAt`, `lastUsedAt`. Removing a device deletes its credential.

### StaffInvitation and one-time links (`StaffLink`) — slice 5

`staffLoginId`, `purpose` (`INVITE` \| `SIGN_IN` \| `SUPPORT`), `tokenHash` (SHA-256), `expiresAt` (invite 7 days, sign-in 15 minutes), `usedAt`. TTL index on `expiresAt`. Single use.

### StaffSession (`StaffSession`) — slice 5

`staffLoginId`, `refreshTokenHash`, `family` (rotation chain), `expiresAt` (12 hours, or 30 days if the device is remembered), `revokedAt`. Reusing a rotated token revokes the whole family.

### StaffCeremony (`StaffCeremony`) — slice 5

A WebAuthn challenge between its two requests: `challenge`, `purpose`, `staffLoginId`, `expiresAt` (5 minutes, TTL index).

### SupportGrant (`SupportGrant`) — slice 5

`operatorEmail`, `grantedBy` (owner's `StaffLogin` id), `startsAt`, `endsAt` (at most `startsAt` + 8 hours), `endedAt` (owner ended early), `reason`. Every request made under it carries the grant id in the audit log (FR-006).

### shedLock (`shedLock`) — slice 3

ShedLock's own collection (`_id` lock name, `lockUntil`, `lockedAt`, `lockedBy`). Feature code never reads it.

## Changed

| Document (contract) | Change | Slice |
|---|---|---|
| `BjjEireCompetition` ([bjjeire-competition.md](../database-contracts/bjjeire-competition.md)) | Java type renamed `Competition`; **collection name unchanged** (research R2). Adds `locationId` (hosting location, required). Its day is shown in the location's time zone | 1, 4 |
| `BjjEireCompetitionRegistration` ([bjjeire-competition-registration.md](../database-contracts/bjjeire-competition-registration.md)) | Adds `locationId` (copied from the competition). `payment` gains `stripeAccount` (null = the platform's own account, before connection) and `applicationFeeCents` | 4, 6 |
| `Product` ([product.md](../database-contracts/product.md)) | Adds `locationId` (selling location) | 4 |
| `MerchOrder` ([merch-order.md](../database-contracts/merch-order.md)) | Adds `locationId` (one per order; checkout refuses a basket spanning locations). `payment` gains `stripeAccount` and `applicationFeeCents` | 4, 6 |
| `Account` ([account.md](../database-contracts/account.md)) | No field change. The issuer it is keyed by becomes the platform athlete issuer (ADR-0023), which is today's account issuer | — |
| `AuditLog` | Entries gain `staffLoginId` and, under support access, `supportGrantId` | 5 |

## The data move (research R8)

Idempotent, at start-up, logging counts: create `OrganisationSettings` and the first `Location` if absent; set `locationId` on every competition, sign-up, product and order that lacks it; invite the first owner if no owner exists. Counts of competitions, divisions, sign-ups, results, accounts, products and orders are equal before and after (SC-003).
