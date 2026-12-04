# Contract: Tenant API changes (planned)

Changes to the tenant app's HTTP surface, `bjjeire-api`, by sub-record. Planned only. Each sub-record moves what it builds into `specs/stc/<feature>/contract.yaml` and the OpenAPI artifact. Breaking changes are intended and marked `feat!:` (ADR-0002).

## Write kinds after amendment 1.5.0

| Kind | Token | Gate |
|---|---|---|
| Staff | The tenant's own issuer (R5). `role` and `locations` claims | The route's module flag. Owner-only routes also check `role=owner` |
| Athlete | The platform athlete issuer (R4) | The route's module flag |
| Guest order | None, or an athlete token. An invalid token answers 401 (as today) | `Merch` |
| Internal | A platform-signed JWT + mesh identity | Always on. Not public |

The current admin Entra scope `access_as_writer` is removed from tenants. It exists only for operators, in the control plane.

## 006: retire the directory

| Route | Change |
|---|---|
| `GET /api/v1/gym`, `/bjjevent`, `/store`, `/competition` (and `/{id}`) | `410 Gone` with a problem document `urn:bjjeire:directory-closed` for one release, then removed (#9004) |
| `POST/PUT/DELETE` on the same routes | `410 Gone`, then removed |
| `GET /api/v1/featureflag` | Drops `BjjEvents`, `Gyms`, `Stores`, `GymsMap`, `EventsMap` and the directory's `Competitions` |

## 007: tenant-ready

| Method & path | Kind | Purpose |
|---|---|---|
| `GET /config.json` (served by the web image) | Public | Runtime SPA config (R10) |
| `POST /api/v1/staff/auth/passkey/options`, `.../passkey/verify` | Public | Passkey sign-in → access token + refresh cookie |
| `POST /api/v1/staff/auth/link`, `.../link/verify` | Public | Emailed one-time link (first sign-in, fallback) |
| `POST /api/v1/staff/auth/refresh`, `.../logout` | Cookie | |
| `GET/POST /api/v1/staff`, `PATCH/DELETE /api/v1/staff/{id}` | Staff: owner, or manager for their own locations (not owners) | Invite and manage staff logins. Refuses removing or demoting the last owner (FR-022) |
| `GET/POST /api/v1/location`, `PATCH /api/v1/location/{id}` | Public read; staff (owner) write | FR-025 |
| `GET/PATCH /api/v1/organisation/settings` | Public read of brand; owner write | Payment mode, logo, contact |
| `POST /api/v1/organisation/payment-accounts/connect` | Owner | → the onboarding link from the control plane |
| `/api/v1/bjjeire-competition/**` → `/api/v1/competition/**` | | Renamed (breaking), with today's operations |
| `/api/v1/account/**` | Athlete | Now the athlete issuer. Same shapes as ADR-0019 |
| `/api/v1/order/stripe-webhook`, `/api/v1/registration/stripe-webhook` | | **Removed**. Replaced by `POST /internal/v1/stripe-events` |

## 009: competitions hosting

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `POST /api/v1/competition/{id}/registrations/{rid}/check-in` | Staff | | #9033 |
| `POST /api/v1/competition/{id}/registrations/{rid}/weigh-in` | Staff | `{ weightKg }` → `{ outcome }` | #9033 |
| `POST /api/v1/competition/{id}/brackets` | Staff | Generate for `{ divisionKeys[] }`. Returns brackets with their seed | #9034 |
| `PATCH /api/v1/competition/{id}/brackets/{divisionKey}` | Staff | Swap or move slots before lock | #9034 |
| `GET /api/v1/competition/{id}/brackets` | Public | Brackets with match states | #9036 |
| `PUT /api/v1/competition/{id}/mats` | Staff | Mats and division order | FR-035 |
| `GET /api/v1/competition/{id}/snapshot` | Staff | Offline snapshot with `version` per match and registration (R9) | #9037 |
| `POST /api/v1/competition/{id}/sync` | Staff | Body `{ deviceId, commands: [MatchCommand] }` (up to 500) → `{ results: [{ opId, outcome, current? }], conflicts: [...] }`. Idempotent by `opId` | #9035, #9037 |
| `GET /api/v1/competition/{id}/conflicts`, `POST .../conflicts/{cid}/resolve` | Staff | `{ chosenOpId }` | FR-038 |
| `GET /api/v1/competition/{id}/live` | Public | `text/event-stream` of match results. Polling fallback on `/brackets` | #9035 |
| `GET /api/v1/competition/{id}/results` | Public | Placings by division, team points by location | #9036 |

## 010: memberships

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `GET /api/v1/membership-plan?locationId` | Public | Plans on sale | #9040 |
| `POST/PATCH /api/v1/membership-plan[/{id}]` | Staff: owner or manager | | #9040 |
| `GET /api/v1/waiver` | Public | Current waiver text and version | #9041 |
| `POST /api/v1/membership` | Athlete | `{ planId, joinedLocationId, waiver: { version, signedName } }` → Stripe Checkout (subscription mode on the payee account) | #9041 |
| `GET /api/v1/account/memberships` | Athlete | Own memberships | FR-060 |
| `POST /api/v1/membership/{id}/freeze`, `/unfreeze`, `/change-plan`, `/cancel` | Athlete (own) or staff | Under the plan's rules | #9043 |
| `GET /api/v1/membership?state&locationId&page` | Staff (scoped) | Member list | #9046 |
| `GET/POST/PATCH /api/v1/timetable` | Public read; staff write | Class sessions per location | FR-044 |
| `POST /api/v1/attendance` | Athlete (self) or staff (front desk) | `{ classSessionId }` → 201, or 403 with a reason when not covered (FR-047) | #9044 |
| `POST /api/v1/athlete/{oid}/promotions` | Staff: coach or above | | #9045 |
| `GET /api/v1/dashboard/memberships?from&to&locationId` | Staff: owner or manager | Active, new, cancelled, past due, revenue, attendance | #9046 |

## 012: AI foundation (and the AI parts of 008, 009 and 010)

Operations the assistant may call are marked in the OpenAPI with:

```yaml
x-ai-tool: { kind: read|write, confirm: true|false, summary: "<one line>" }
```

Write tools always have `confirm: true`. An unmarked operation isn't available to the assistant.

| Method & path | Kind | Purpose | Spec |
|---|---|---|---|
| `POST /api/v1/assistant/messages` | Staff or athlete | `{ conversationId?, text, attachments? }` → `text/event-stream`: answer chunks, tool calls, and `proposal` events `{ proposalId, tool, diff }` | #9071, #9072 |
| `POST /api/v1/assistant/proposals/{id}/confirm`, `.../reject` | The same user | Executes or discards. Execution replays the tool with `X-Confirmation: <token>` | #9072 |
| `GET /api/v1/assistant/actions?from&to&userId` | Staff: owner | The AI activity log | #9073 |
| `GET /api/v1/assistant/usage?month` | Staff: owner | Use against the allowance | #9077 |
| `POST /mcp` (streamable HTTP) | Staff or athlete token | The same tools for external AI clients. Writes return the proposal, and confirmation is required as above | FR-070 |
| `POST /api/v1/member-import` (multipart) | Owner | Upload → `{ importJobId }`, then the proposed mapping | #9070 |
| `GET/PATCH /api/v1/member-import/{id}` | Owner | Review and correct the mapping, see the flags | #9070 |
| `POST /api/v1/member-import/{id}/run`, `.../undo` | Owner | Import, or undo within 7 days | FR-073 |
| `GET /api/v1/member-risk?locationId`, `PATCH .../{id}` | Staff: coach and above (scoped) | List with reasons and drafts. Mark as contacted or dismissed | #9074 |
| `POST /api/v1/competition/drafts` | Staff | `{ description?, rulesFile? }` → proposed divisions, prices and dates (not saved until accepted) | #9075 |
| `GET/POST /api/v1/translation`, `POST .../{id}/approve` | Staff; approving a waiver needs an owner | | #9076 |

**AI-originated writes**: any write that carries the header `X-Ai-Origin: true`, which the assistant always sets, is refused with `428 Precondition Required` unless a valid `X-Confirmation` token comes with it. This holds for all routes, enforced by one filter.

## Feature flags after 007

`Competitions` (hosting), `Merch`, `Memberships`, `Assistant` (on when the plan's AI allowance is above 0). Each fails closed. They're set from the plan by provisioning (R11).
