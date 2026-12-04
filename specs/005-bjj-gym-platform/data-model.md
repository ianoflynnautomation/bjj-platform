# Data Model: All-in-One BJJ Gym Platform

**Spec**: [spec.md](spec.md) · **Research**: [research.md](research.md)

There are two stores. Neither ever holds the other's data:

- **Control plane** (database `platform`, EU only): the organisation registry and anything that crosses tenants. It holds no member, staff or payment detail.
- **Tenant** (database `org_<slug>`, in the organisation's region): everything else, single-tenant.

All ids are 24-hex ObjectIds unless noted. Times are UTC instants, shown in the location's IANA time zone. Money is stored in minor units with an ISO 4217 currency. GeoJSON is `[longitude, latitude]`. Each entity below gets a `specs/database-contracts/<entity>.md` in the sub-record that builds it.

---

## Control plane (`platform`)

### Organisation

| Field | Type | Rules |
|---|---|---|
| `slug` | string | Unique, `^[a-z0-9-]{3,40}$`, from a reserved-word deny list. Immutable after `active` |
| `name` | string | 1–120 characters |
| `region` | enum `eu`, `us` | Chosen at sign-up. Changed only by an operator (FR-026) |
| `ownerEmail` | string | The first owner. Used to bootstrap a staff login |
| `planId` | ref Plan | |
| `state` | enum | See the state machine below |
| `ring` | int 0–2 | Release ring (R12) |
| `pinUntil` | instant? | Competition-day release freeze |
| `paymentMode` | enum `central`, `perLocation` | Mirrors the tenant setting, for routing |
| `graceDays` | int | Default 14 |
| `createdAt`, `stateChangedAt` | instant | |

State: `setting_up → active`, `active ↔ past_due`, `past_due → suspended` (when the grace period ends), `suspended → active` (on payment), `active|suspended → closing` (by the owner or the operator), `closing → closed` (after 30 days). `setting_up → failed` (provisioning error, refunded).

### Plan

`id`, `name`, `modules` (a set of `Competitions`, `Merch`, `Memberships`), `stripePriceId` (platform account), `monthlyPrice` + `currency`, `apiReplicas` (1 or 2), `quota` (CPU and memory), `applicationFeeBps`, `aiMonthlyAllowance` (minor units + currency), `active`.

### PlatformSubscription

`organisationId`, `stripeCustomerId`, `stripeSubscriptionId`, `status` (Stripe's), `currentPeriodEnd`, `lastPaymentStatus`.

### ProvisioningRun

`organisationId`, `kind` (`create`, `updatePlan`, `suspend`, `resume`, `close`, `changeRing`), `steps[]` (`name`, `status`, `at`, `error?`), `status` (`pending`, `running`, `succeeded`, `failed`), `startedAt`, `finishedAt`. Backs the progress view (#9012) and the operator alerts.

### ConnectedAccountRoute

`stripeAccountId` (unique), `organisationId`, `locationId?` (null in central mode), `region`. Used to route Connect events (R7).

### StripeEventForward

`stripeEventId` (unique), `stripeAccountId`, `organisationId`, `status` (`queued`, `delivered`, `failed`), `attempts`, `lastError?`. An outbox, delivered at least once. The tenant dedupes.

### CompetitionListing

`organisationId`, `competitionId` (the tenant's id; unique with the organisation), `name`, `startDate`, `endDate`, `city`, `country`, `organisationName`, `locationName`, `url`, `status` (`published`, `cancelled`, `finished`), `updatedAt`. Public fields only (R8).

### AthleteOrganisationLink

`athleteOid` (the athlete issuer's subject), `organisationId`, `kinds` (a set of `member`, `competitor`, `buyer`), `firstSeenAt`. Unique on (`athleteOid`, `organisationId`). It holds no name, email or activity (FR-061).

### OperatorAuditEntry

`operatorOid`, `action`, `organisationId?`, `detail`, `at`. Also records break-glass grants (R5).

---

## Tenant (`org_<slug>`)

### OrganisationSettings (singleton)

`slug`, `name`, `region`, `logoUrl`, `contactEmail`, `paymentMode` (`central`, `perLocation`), `centralStripeAccountId?`, `suspended` (bool, mirrors read-only mode), `waiverText` + `waiverVersion` (Memberships).

### Location (new)

| Field | Type | Rules |
|---|---|---|
| `name` | string | Unique within the organisation |
| `address` | Location (existing common type) + GeoJSON point `[lng, lat]` | |
| `country` | ISO 3166-1 alpha-2 | |
| `timeZone` | IANA id | |
| `currency` | ISO 4217 | Prices of plans sold here |
| `stripeAccountId` | string? | Required before the location can sell in `perLocation` mode (edge case) |
| `status` | `active`, `closed` | Closing keeps history (FR-025) |

### StaffLogin (new) and StaffCredential (new)

- **StaffLogin**: `email` (unique), `displayName`, `role` (`owner`, `manager`, `coach`, `frontDesk`), `scope` (`organisation`, or `locations: [locationId]`; always `organisation` for `owner`), `status` (`invited`, `active`, `disabled`), `competitionDevice` (bool, for 12-hour refresh), `createdBy`, `lastSignInAt`.
- **Invariant**: at least one `active` owner, so the last owner can't be disabled or demoted (FR-022).
- **StaffCredential**: `staffLoginId`, the WebAuthn credential (`credentialId`, `publicKey`, `signCount`, `transports`), `createdAt`, `lastUsedAt`.

### Athlete (was `Account`, ADR-0019)

Keyed by `athleteOid` from the platform athlete issuer. It keeps today's profile fields (name, date of birth, gender, belt, weight, team), now with `homeLocationId?`. The tenant holds only athletes who joined, signed up or bought here.

### Competition (was `BjjEireCompetition`)

Today's fields, plus:

- `hostLocationId`: the payee in `perLocation` mode;
- `entry`: always `open` (FR-037);
- `teamPointsBy`: `location`;
- `status` gains `inProgress`.

**Division** (embedded, as today), plus `matIds[]` and `order`.

### Registration (existing)

Adds `locationId?` (the competitor's gym, if a member of this organisation, otherwise free-text `team`), `checkIn` (`at`, `byStaffLoginId`), `weighIn` (`weightKg`, `at`, `outcome`: `ok`, `moved`, `disqualified`), `stripeAccountId` (the payee).

### Bracket (new, 009)

`competitionId`, `divisionKey`, `format` (`singleElimination`, `roundRobin`), `seed` (an int, so generation is reproducible), `generatedAt`, `lockedAt?` (when the first match starts), `slots[]`.

### Match (new, 009)

| Field | Type | Rules |
|---|---|---|
| `competitionId`, `divisionKey`, `round`, `position` | | Unique together |
| `matId`, `order` | | |
| `competitorA`, `competitorB` | registrationId? | Empty slot = bye or waiting |
| `state` | `scheduled`, `onMat`, `finished`, `conflicted` | |
| `result` | `{ winner, method: points\|advantage\|penalty\|submission\|decision\|dq\|walkover, pointsA, pointsB, advA, advB, penA, penB, submission? }` | |
| `version` | long | Bumped on each applied command |

### MatchCommand (new, 009: offline operation log)

`opId` (UUIDv7, unique), `deviceId`, `staffLoginId`, `competitionId`, `target` (`matchId` or `registrationId`), `type` (`checkIn`, `weighIn`, `moveDivision`, `editBracket`, `startMatch`, `recordResult`, `withdraw`), `payload`, `baseVersion`, `createdAtDevice`, `receivedAt`, `outcome` (`applied`, `merged`, `conflicted`, `rejected`).

### SyncConflict (new, 009)

`competitionId`, `target`, `commandIds[]` (two or more), `state` (`open`, `resolved`), `resolvedBy?`, `resolution?` (the chosen `opId`), `resolvedAt?`. A conflicted match isn't published until resolved (FR-038).

### Product and Order (existing)

Add `locationId?` (the seller in `perLocation` mode) and `stripeAccountId` (the payee). Prices stay in the selling location's currency.

### MembershipPlan (new, 010)

`name`, `kind` (`recurring`, `fixedTerm`, `classPack`), `price` + `currency`, `interval` (`week`, `month`, `year`; recurring), `termLength?`, `classCount?`, `signUpFee?`, `trialDays?`, `locationIds[]` (one or more; empty = all), `sellingLocationRule` (paid to the joining location, as Q3 decided), `freezeAllowed`, `prorationAllowed`, `pastDueAccess` (`allow`, `deny`), `status` (`active`, `archived`), `stripePriceId` (on the payee account).

### Membership (new, 010)

`athleteOid`, `planId`, `joinedLocationId` (the payee), `stripeSubscriptionId?`, `state`, `currentPeriodEnd`, `classesRemaining?`, `waiverSignatureId`, `history[]`.

State: `pending` (waiver or payment outstanding) → `active` ↔ `pastDue` (retries exhausted, #9042) → `cancelled`; `active ↔ frozen`; `active → cancelled` (at period end); `fixedTerm` → `expired`.

### WaiverSignature (new, 010)

`athleteOid`, `waiverVersion`, `signedName`, `signedAt`, `ip`, `userAgent`. Immutable.

### ClassSession (new, 010)

`locationId`, `title`, `coachStaffLoginId?`, `weekday` + `startLocalTime` + `durationMinutes` (recurring) or `startsAt` (one-off), `capacity?`, `active`.

### Attendance (new, 010)

`athleteOid`, `classSessionId`, `locationId`, `occurredAt`, `method` (`self`, `frontDesk`), `membershipId`. Refused with a reason when the membership doesn't cover the location (FR-047).

### Promotion (new, 010)

`athleteOid`, `belt` (`white`, `blue`, `purple`, `brown`, `black`, plus the kids' belts), `stripes` 0–4, `awardedAt`, `awardedByStaffLoginId`, `locationId`.

### AiConversation (new, 012)

`userKind` (`staff`, `athlete`), `userId`, `messages[]` (`role`, `content`, `toolCalls[]`, `at`), `createdAt`. A TTL index deletes it after 30 days (R17).

### AiProposal (new, 012)

`conversationId`, `tool` (the operation id), `request`, `diff`, `hash` (SHA-256 of tool + request + diff), `confirmationToken` (single use), `expiresAt` (5 minutes), `state` (`proposed`, `confirmed`, `expired`, `rejected`).

### AiAction (new, 012; in the `audit` package)

`userKind`, `userId`, `prompt` (truncated), `tool`, `proposalHash`, `confirmedAt`, `result` (`succeeded`, `failed`), `resourceRefs[]`. Kept as long as the audit log (FR-072).

### AiUsage (new, 012)

`month` (`YYYY-MM`), `feature` (`assistant`, `import`, `risk`, `competitionSetup`, `translation`), `model`, `inputTokens`, `outputTokens`, `costMinor` + `currency`. Unique on (`month`, `feature`, `model`). Checked against the plan's `aiMonthlyAllowance` before each call (FR-079).

### ImportJob (new, 008)

`fileRef` (tenant Blob), `source` (free text, for example "Gymdesk"), `proposedMapping` (column → field), `confirmedMapping`, `rows` (`total`, `ready`, `duplicates`, `flagged`), `flags[]` (`row`, `reason`: `noEmail`, `minorNoGuardian`, `existingMember`, `invalid`), `state` (`uploaded`, `mapped`, `reviewed`, `imported`, `undone`), `importedAt`, `undoUntil` (7 days). Each imported record carries `importJobId` (FR-073).

### MemberRiskSignal (new, 010)

`membershipId`, `athleteOid`, `locationId`, `score` 0–1, `reasons[]` (for example `attendanceDrop: 4 → 1 per week`, `pastDue`), `computedAt`, `draftMessage?`, `state` (`open`, `contacted`, `dismissed`). Never created for members under 18 (FR-078).

### Translation (new, 012)

`sourceKind` (`timetable`, `competition`, `waiver`, `email`), `sourceId`, `sourceVersion`, `language` (BCP 47), `text`, `state` (`draft`, `approved`), `approvedBy?`. Waivers are used only when `approved` (FR-076).

### Retired (006)

`Gym`, `BjjEvent`, `Store`, `Competition` (directory). Archived to Blob storage, then dropped. Their database contracts are marked withdrawn.

---

## Relationships (summary)

```text
platform.Organisation 1─* ConnectedAccountRoute
platform.Organisation 1─* CompetitionListing        ← pushed from tenant Competition
platform.Organisation *─* athleteOid (AthleteOrganisationLink)

tenant: Location 1─* StaffLogin(scope) · ClassSession · Attendance · Product · Competition(host)
        MembershipPlan *─* Location;  Membership *─1 MembershipPlan, *─1 Athlete
        Competition 1─* Division 1─1 Bracket 1─* Match;  Match 1─* MatchCommand;  SyncConflict *─1 Match
        Registration *─1 Competition, *─1 Athlete
```
