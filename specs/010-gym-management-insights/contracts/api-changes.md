# Contract: API changes in 010

All changes are additive (ADR-0002): new routes, new flag keys, new schemas. No existing route or field changes shape. Each route family lists the flag that gates it (404 while off everywhere, research R2), the permission that guards it, and the slice that adds it. Location-scoped staff only reach records of their locations, and a feature that is off at a location answers 404 for that location's records.

Every write operation carries an `x-ai-tool` marking (`kind: write`, `confirm: true`) so agents and the MCP endpoint get it (FR-092). Reads carry `kind: read`.

## Feature flags and the features page (S1)

| Route | Auth | Notes |
|---|---|---|
| `GET /api/v1/featureflag` | public | Unchanged shape. New keys: `Gym`, `Attendance`, `BeltTracking`, `Billing`, `Booking`, `PointOfSale`, `FacilityAccess`, `MemberApp`, `Dashboard`, `Reporting`, `AttendanceAnalytics`, `RevenueForecasting`, `MemberInsights`. Value = on at any location |
| `GET /api/v1/featureflag/locations` | public | `{ "<locationId>": { "<flag>": bool } }` for open locations (`#9206`) |
| `GET /api/v1/feature/admin` | owner | Every feature: description key, entitled, scope, locationIds, agent, needs, readOnlyUntil (`#9200`) |
| `PUT /api/v1/feature/admin/{feature}` | owner | `{ scope, locationIds, agent, version }`. 409 `urn:bjjeire:feature-not-entitled` (`#9202`), 409 `urn:bjjeire:feature-needs` with the missing features (`#9203`), 409 `urn:bjjeire:feature-off-impact` with the impact unless `confirmImpact: true` (`#9204`) |
| `POST /api/v1/feature/admin/preset` | owner | `{ preset: essentials|complete, dryRun }`. A dry run returns the change list (FR-005) |

Non-owners get 403 on `/api/v1/feature/admin/**` (`#9205`). A support session is refused the same way.

Shipped detail for S1. Members and Timetable are rows that follow Gym (`follows: Gym`) and are not stored and not `featureflag` keys. Switching them is 400 `Feature` `FOLLOWS_GYM`. Insights features refuse `chosenLocations` (400 `Scope`). `locationIds` is only for `chosenLocations`; each id must be an open location (400 `LocationIds`). A missing version is 400 `Version`. A stale version is 409 `urn:bjjeire:conflict`. The preset body may include `confirmImpact`. The change list is `{ dryRun, changes: [{ feature, scope, locationIds }], impacts }`. There is no named sellable plan: `#9202` says "{Feature} is not included in this organisation's plan." A downgrade sets `readOnlyUntil` and writes answer 409 `urn:bjjeire:feature-read-only` until that instant. `GET /api/v1/featureflag` and the locations read carry `x-ai-tool` `kind: read`. The admin writes carry `kind: write`, `confirm: true`.

## Members, plans and timetable (S2) — flag `Gym`

| Route family | Permission | Notes |
|---|---|---|
| `/api/v1/member/admin` (list, get, create, update, erase), `/payer` | `MEMBER_VIEW` (owner, manager, coach, front desk; contact details per spec 007 FR-001b), `MEMBER_MANAGE` (owner, manager, front desk) | |
| `/api/v1/member/admin/{id}/payment` (manual) | `PAYMENT_RECORD` (owner, manager, front desk) | Billing off only at that location (`#9210`) |
| `/api/v1/membership-plan/admin` | `PLAN_MANAGE` (owner, manager) | |
| `/api/v1/membership-plan` | public | Plans on the public join page |
| `/api/v1/membership/admin` (freeze, change, cancel) | `MEMBER_MANAGE` | |
| `/api/v1/timetable/admin` (classes, sessions, cancel session) | `TIMETABLE_MANAGE` (owner, manager) | Cancelling a session notifies booked members (FR-045) |
| `/api/v1/timetable` | public | Week view per location |
| `/api/v1/me/membership`, `/api/v1/me/family` | athlete (`ROLE_ACCOUNT`) | The member's own records and those they pay for |

## Attendance and access (S3) — flags `Attendance`, `FacilityAccess`

| Route | Auth | Notes |
|---|---|---|
| `POST /api/v1/attendance/kiosk/pair` | owner, manager | Returns a device token once |
| `POST /api/v1/attendance/kiosk/check-in` | kiosk device token (`CHECK_IN_KIOSK`) | `{ code, sessionId?, opId, at }`; idempotent by `opId` (`#9220`, `#9223`) |
| `POST /api/v1/attendance/kiosk/sync` | kiosk device token | Batch of queued check-ins |
| `GET /api/v1/attendance/kiosk/today` | kiosk device token | Today's sessions and valid codes with access windows |
| `POST /api/v1/attendance/admin/roll-call` | `ATTENDANCE_RECORD` (owner, manager, coach) | |
| `GET /api/v1/attendance/admin/refusal` | `ATTENDANCE_RECORD` | The last day's refusals staff can still override (`#9221`) |
| `POST /api/v1/attendance/admin/{id}/override` | `ATTENDANCE_RECORD` | Reason required (`#9221`) |
| `POST /api/v1/me/check-in` | athlete | Rotating app code verified server-side |
| `GET /api/v1/access/admin/log` | owner, manager | `#9262` |

## Belt tracking (S4) — flag `BeltTracking`

| Route family | Permission | Notes |
|---|---|---|
| `/api/v1/belt/admin/system`, `/requirement`, `/curriculum` | `BELT_SETUP` (owner) | |
| `POST /api/v1/belt/admin/rank` | `BELT_SETUP` (owner) | `#9234`: an imported rank and its date. No mail, no event. 409 if the member already holds a rank in the system |
| `GET /api/v1/belt/admin/readiness` | `BELT_PROMOTE` (owner, manager, coach) | `#9231`. `locationId` optional: without it, every location the caller reaches where Belt tracking is on; each row names the location a promotion is recorded at |
| `POST /api/v1/belt/admin/promotion`, `/sign-off` | `BELT_PROMOTE` | 409 `urn:bjjeire:promotion-exists` on a duplicate or a step not above the held rank; 409 `conflict` when the location does not use the system or a correction is not of the latest promotion; 400 `DATE_IN_FUTURE`, `DATE_TOO_EARLY` |
| `GET /api/v1/belt/admin/member/{id}` | `MEMBER_VIEW` | Ranks and history (superseded left out), for the member profile (`#9232`) |
| `GET /api/v1/me/progress` | athlete | `#9233` |

## Billing (S6) — flag `Billing`

| Route | Auth | Notes |
|---|---|---|
| `POST /api/v1/join` | public or athlete | Plan, waiver, payer, children, discount code; returns `setupUrl`, the processor's hosted page for saving a payment method (`#9211`, `#9212`, `#9213`). Built in S6 |
| `GET /api/v1/billing/admin/member/{memberId}` | `MONEY_FIGURES` | Invoices, payments and refunds for one member (`#9215`). Built in S6 |
| `POST /api/v1/billing/admin/payment/{paymentId}/refund` | `REFUND` | Full or partial (`#9215`). Built in S6 |
| `/api/v1/billing/admin/discount`, `/discount/{id}`, `/membership/{membershipId}/discount` | `PLAN_MANAGE` | `#9213`. Built in S6 |
| `/api/v1/billing/admin/settings/{locationId}` | owner | Tax, retries, methods. The past-due policy stays in access settings (S3); the financial year end waits for S11. Built in S6 |
| `GET /api/v1/me/billing`, `POST /me/billing/payment-method`, `POST /me/billing/invoice/{invoiceId}/pay` | athlete (payer) | Invoices, the saved method's kind, a hosted page to change it or to pay an invoice now. Built in S6 |
| `POST /internal/v1/stripe-events` | platform service | Existing route (ADR-0025); new event kinds interpreted by the Stripe adapter |

## Booking (S7) — flag `Booking`

| Route | Auth | Notes |
|---|---|---|
| `POST /api/v1/me/booking`, `DELETE /api/v1/me/booking/{id}` | athlete (member or payer) | 409 `urn:bjjeire:session-full` → waitlist offered (`#9240`) |
| `/api/v1/booking/admin` (lists, move, cancel) | `BOOKING_MANAGE` (owner, manager, front desk) | |
| `/api/v1/booking/admin/rules`, `/private-slot` | owner, manager; coaches manage their own slots | |
| `POST /api/v1/trial` | public | Rate-limited; trial limit per email (`#9244`) |

## Members' app (S8) — flag `MemberApp`

| Route | Auth | Notes |
|---|---|---|
| `GET /api/v1/me/push-subscription` | athlete | The member's phones. As built in S8 |
| `POST /api/v1/me/push-subscription` | athlete | Body `{ endpoint, keys: { p256dh, auth } }`. The keys are unpadded base64url (the browser subscription's `toJSON()` form). `endpoint` must be `https://` or 400 `Endpoint` / `FIELD_INVALID`. Response `{ id, endpoint, kinds }` 201. The same endpoint again is 409 and does not refresh the keys: the phone deletes, then posts (`#9272`) |
| `DELETE /api/v1/me/push-subscription/{id}` | athlete | 204. A second delete, or another member's subscription, is 404 |
| `PUT /api/v1/me/push-subscription/{id}/kinds` | athlete | Body the four booleans `booking`, `waitlist`, `payment`, `promotion`. Each is required. Default on subscribe is all true (`#9272`) |
| `GET /api/v1/me/notification-kinds`, `PUT /api/v1/me/notification-kinds` | athlete | The email switches for the same four kinds. No document means all on. A kind the member turns off is stored here and on every phone, because a phone-only off would still email (`#9272`). Not a member is 404 |
| `GET /api/v1/me/organisations` | athlete | `{ athleteId, organisations: [{ id, name, url, logoUrl, current }] }`. The current organisation is this tenant. Others come from the control plane's `GET /platform/v1/me/organisations` (the athlete's bearer token; each `slug` is this response's `id`) when `bjj-platform.control-plane.base-url` is set. A blank URL, or a call with no athlete token, returns only the current organisation. This API does not write the athlete index. Does not require a local member record (`#9271`) |
| `GET /api/v1/me/check-in` | athlete | `{ code, expiresAt }`. `code` is `memberId.code`, accepted as is by the tablet and the app. The rotating check-in code (Attendance, 30-second HMAC). The home screen shows it while Attendance is on (`#9270`) |
| `GET /manifest.webmanifest` | public | Served by the web image. `/site.webmanifest` is the same rendered file. Optional config keys fall back (see spa-and-config.md) |

## Point of sale (S9) — flag `PointOfSale`

| Route | Auth | Notes |
|---|---|---|
| `/api/v1/pos/admin/sale` | `POS_SELL` (owner, manager, front desk) | `#9250` |
| `/api/v1/pos/admin/reader` | owner, manager | Pair a Terminal reader to a location |
| `/api/v1/pos/admin/till-day` | `TILL_CLOSE` (owner, manager) | `#9253` |
| `/api/v1/pos/admin/item` | owner, manager | Non-merch items |

## Insights (S5, S10–S12)

| Route | Flag | Permission | Notes |
|---|---|---|---|
| `GET /api/v1/dashboard/admin` | `Dashboard` | `DASHBOARD_VIEW` (all staff; money fields only with `MONEY_FIGURES`) | `#9280`–`#9283` |
| `GET /api/v1/dashboard/admin/figure/{key}` | `Dashboard` | `DASHBOARD_VIEW`; money keys need `MONEY_FIGURES` | As built in S5: the dashboard's own drill-down, so it answers while `Reporting` is off (the `Reporting` gate filter would 404 a route under `/report`). Same query definition as the figure (FR-081) |
| `GET /api/v1/report/admin/{metric}`, `/export`, `/schedule` | `Reporting` | `REPORT_VIEW` (owner, manager); money metrics need `MONEY_FIGURES` | `#9290`, `#9291` |
| `GET /api/v1/report/admin/drilldown` | `Reporting` | as above | Same query definition as the figure (FR-081). The dashboard's drill-down is `/api/v1/dashboard/admin/figure/{key}` (S5); S10 reuses the same metric catalogue |
| `GET /api/v1/attendance-analytics/admin/*` | `AttendanceAnalytics` | `REPORT_VIEW` | `#9300`, `#9301` |
| `GET`, `POST /api/v1/forecast/admin` (what-if) | `RevenueForecasting` | owner, manager with `MONEY_FIGURES` | `#9310`–`#9312` |
| `GET /api/v1/member-insights/admin` | `MemberInsights` | `INSIGHTS_VIEW` (owner, manager, coach) | `#9320`, `#9324` |
| `GET /api/v1/member-insights/admin/member/{memberId}`, `/look-back` | `MemberInsights` | `INSIGHTS_VIEW` | As built in S12: one member's reasons, history and drafted message (`#9321`), and the 90-day look-back (`#9323`) |
| `GET`, `PUT /api/v1/me/insights-opt-out` | `MemberInsights` | athlete | FR-086a. As built in S12, `GET` reads the member's choice for `/m/settings` |

## Agents (S13)

No new routes. The umbrella AI foundation serves the assistant and `/mcp`. This record adds `x-ai-tool` markings and, for reporting, a read tool `report.plan` that takes a query plan over the metric catalogue (research R5).

## New staff permissions

Added to `StaffPermission` (the one table of role rules, spec 007 FR-001a):

| Permission | Owner | Manager | Coach | Front desk |
|---|---|---|---|---|
| `MEMBER_VIEW` | ✓ | ✓ | ✓ | ✓ |
| `MEMBER_MANAGE` | ✓ | ✓ | | ✓ |
| `PAYMENT_RECORD` | ✓ | ✓ | | ✓ |
| `PLAN_MANAGE` | ✓ | ✓ | | |
| `TIMETABLE_MANAGE` | ✓ | ✓ | | |
| `ATTENDANCE_RECORD` | ✓ | ✓ | ✓ | ✓ |
| `BELT_SETUP` | ✓ | | | |
| `BELT_PROMOTE` | ✓ | ✓ | ✓ | |
| `BOOKING_MANAGE` | ✓ | ✓ | | ✓ |
| `POS_SELL` | ✓ | ✓ | | ✓ |
| `TILL_CLOSE` | ✓ | ✓ | | |
| `DASHBOARD_VIEW` | ✓ | ✓ | ✓ | ✓ |
| `REPORT_VIEW` | ✓ | ✓ | | |
| `INSIGHTS_VIEW` | ✓ | ✓ | ✓ | |

`MONEY_FIGURES` and `REFUND` keep their spec 007 roles. Feature switching uses `ORGANISATION_MANAGE` (owner).
