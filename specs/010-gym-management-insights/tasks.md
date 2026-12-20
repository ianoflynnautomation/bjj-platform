---
description: "Tasks for spec 010: gym management and insights"
---

# Tasks: Gym Management and Insights

**Input**: `specs/010-gym-management-insights/` (spec, plan, research, data-model, contracts, quickstart)

**Prerequisites**: spec.md, plan.md

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story id from spec.md (US1 … US14)
- Name the feature package or folder. Give an exact file path only when the path is itself a contract, and derive the rest from the code while building

## Path Conventions

- API: `src/bjjeire-api/src/main/java/com/bjjeire/api/<feature>/`
- SPA: `src/bjjeire-app/src/features/<feature>/`
- Seeder (test dataset): `seeder/data-test/<entity>/`
- Acceptance: `bjjeire-tests` (separate PR unless the change is test-only)
- Sibling repos (`bjjeire-gitops`, `bjjeire-deploy`, `bjjeire-terraform-azurerm-aks`): edit from here, never apply or push

## How to build this list

Fourteen slices, S0 to S13 (research R1). Build each one as a pull request with `/build-feature specs/010-gym-management-insights/spec.md`, in the order and with the gates below. Each slice repeats the template's four phases: specs and contracts, failing tests, implementation, verify. Do not start a slice's implementation before its tests fail for the right reason. Each slice ships behind its feature's flag and leaves `main` releasable. Every release is `feat:` (all changes are additive).

| Slice | Stories | Scenarios | Gate |
|---|---|---|---|
| S0 Records | — | — | Nothing |
| S1 Feature switches | US1 | `#9200`–`#9206` | S0 merged |
| S2 Members, plans, timetable | US2 (manual) | `#9210` | S1 |
| S3 Check-in, kiosk, access | US3, US7 | `#9220`–`#9223`, `#9260`–`#9262` | S2 |
| S4 Belt tracking | US4 | `#9230`–`#9235` | S3 |
| S5 Dashboard | US9 | `#9280`–`#9283` | S3, S4 — Essentials complete |
| S6 Billing | US2 (billing) | `#9211`–`#9215` | S2, ADR-0033 |
| S7 Booking | US5 | `#9240`–`#9244` | S2 (S6 for paid private lessons) |
| S8 Members' app | US8 | `#9270`–`#9273` | S3, S7 |
| S9 Point of sale | US6 | `#9250`–`#9253` | S6 |
| S10 Reporting, attendance analytics | US10, US11 | `#9290`, `#9291`, `#9293`, `#9300`, `#9301` | S3, S6 |
| S11 Revenue forecasting | US12 | `#9310`–`#9312` | S6, S10 |
| S12 Member insights | US13 | `#9320`–`#9324` | S3, S6, S10 |
| S13 Agents | US14 (+ `#9292`, `#9302`, `#9313`) | `#9330`–`#9333` | Umbrella AI foundation, ADR-0029/0030, constitution 1.6.0 |

Defaults for business rules not set by the owner are in research.md § Deferred. Build them as settings with those defaults.

---

## Slice S0: Records

**Goal**: the decisions and requirement ranges exist before any code.

### Phase 1: Specs & contracts

- [x] T001 Write `docs/adr/0032-per-organisation-feature-switches.md` from research R2 (entitlement plus owner setting per location, per-location gate, presets, 30-day read-only after a downgrade); add its line to `docs/adr/README.md` and a row to the `AGENTS.md` table ("Feature flags, `featureSettings`, presets, `FeatureGuard`")
- [x] T002 [P] Write `docs/adr/0033-gym-billing-ledger-and-processor-port.md` from research R3 (own schedule and ledger, `PaymentProcessor` port, Stripe first; only the adapter imports Stripe; amends umbrella R7 for memberships); README line and `AGENTS.md` row ("Billing, invoices, `PaymentProcessor`, any new processor")
- [x] T003 [P] Write `docs/adr/0034-insights-fixed-rules-over-rollups.md` from research R4 (metric catalogue, rollups per location, AI never produces a figure); README line and `AGENTS.md` row ("Dashboard, reports, forecast, member health, `metrics`")
- [x] T004 Constitution amendment 1.7.0 in `.specify/memory/constitution.md`: principle V gains the kiosk device token, the public join and trial writes, and per-location fail-closed flags; principle II lists the new packages; dated note with the migration line from plan.md § Decisions
- [x] T005 [P] Create `specs/stc/gym/` and `specs/stc/insights/` (`spec.md` with a section per issue and its owning tier from spec.md § Acceptance Coverage, empty `traceability.md`, `contract.yaml` describing nothing yet)
- [x] T006 [P] Planned acceptance blocks in `/workspaces/bjjeire-tests/specs/features/gym.md` and `insights.md` (new) for the T6 issues in spec.md § Acceptance Coverage, in that repo's wording; scenarios only
- [x] T007 Set spec.md status to "Accepted, S0 built" and update the umbrella `specs/005-bjj-gym-platform/plan.md` § Delivery row "010 Memberships" to point to this record

### Phase 4: Verify

- [x] T008 `/review` the records diff; ADR numbers 0029 and 0030 untouched

---

## Slice S1: An owner chooses which features their gym uses (US1, P1)

**Goal**: every Gym and Insights feature has a switch the owner controls, per location for Gym features.

**Independent test**: quickstart S1. Apply Essentials and Booking disappears; switch it on for one location and it appears there only.

### Phase 1: Specs & contracts

- [x] T009 [US1] Add `#9200`–`#9206` to `specs/features/platform.md` (features page section), `specs/stc/platform/spec.md` and `traceability.md`
- [x] T010 [P] [US1] `specs/database-contracts/feature-settings.md`: `feature` unique wire name; `scope` enum "`off`, `allLocations`, `chosenLocations`. Insights features allow only `off` and `allLocations`"; `locationIds` "present only for `chosenLocations`. Each must be an open location"; `agent` default `false`; `readOnlyUntil`
- [x] T011 [P] [US1] `seeder/data-test/feature-settings/`: a test organisation with Complete applied and one with Essentials

### Phase 2: Tests first

- [x] T012 [P] [US1] T1: flag resolution — entitled ∧ owner scope covers location ∧ every needed feature on there; the dependency table (Booking→Gym timetable, PointOfSale→Billing, RevenueForecasting→Billing, AttendanceAnalytics→Attendance, MemberInsights→Attendance, FacilityAccess→Attendance) (FR-004)
- [x] T013 [P] [US1] `#9201` T1: Essentials preset = Gym, Attendance, BeltTracking, Dashboard (Members and plans, Timetable implied); Complete = every entitled feature; dry run returns the change list without writing
- [x] T014 [P] [US1] `#9200`, `#9202`, `#9203`, `#9205` JUnit IT on `/api/v1/feature/admin`: list shape; 409 `urn:bjjeire:feature-not-entitled`; 409 `urn:bjjeire:feature-needs` naming the missing features; manager, coach and front desk get 403
- [x] T015 [P] [US1] `#9204` JUnit IT: switching off a feature with a contributed `FeatureOffImpact` answers 409 `feature-off-impact` with the impact, succeeds with `confirmImpact: true`, and deletes nothing
- [x] T016 [P] [US1] `#9206` JUnit IT: `/api/v1/featureflag/locations` per location; a request touching a record at a location where the feature is off answers 404 through `FeatureGuard`
- [x] T017 [P] [US1] FR-003 JUnit IT: each new feature's route family answers 404 ahead of authentication while off everywhere (generated over the new gate filters)
- [x] T018 [P] [US1] FR-008 JUnit IT: two `FeatureFlagService` instances on one database; a change on one is seen by the other within the 30-second cache window, and at once on the writer
- [x] T019 [P] [US1] FR-006 JUnit IT: each switch change writes an audit entry with who and when
- [x] T020 [P] [US1] Downgrade JUnit IT: entitlement withdrawn with data present sets `readOnlyUntil` = now + 30 days; writes refused with a problem type; after the date the feature is off
- [x] T021 [P] [US1] Vitest integration: `/admin/features` lists features with entitlement, scope and needs; applying Essentials shows the change list before confirming; non-owners don't see the menu entry
- [x] T022 [P] [US1] Vitest unit: the per-location flag hook; flags refetch on focus and every 60 seconds
- [x] T023 [US1] `#9200`–`#9206` scenarios listed for `bjjeire-tests` (`platform.md`)

### Phase 3: Implementation

- [x] T024 [US1] `web/`: add the 13 flags to `FeatureFlag` with wire names; `FeatureFlagContext` gains optional `locationId`; `FeatureFlagServiceImpl` reads the entitlement (`bjjplatform.entitlements`, from `BJJPLATFORM_ENTITLEMENTS`) and `featureSettings`, cached 30 s and evicted on `FeatureSettingChanged`; `frontendFlags()` keeps the flat shape
- [x] T025 [US1] `web/`: one gate filter per new feature family (404 while off everywhere), registered in `SecurityConfig` ahead of authentication; `FeatureGuard` (shape of `LocationGuard`) for the per-location check
- [x] T026 [US1] `feature/` package: `featureSettings` repository, service (owner-only, dependency and entitlement checks, presets with dry run, `FeatureOffImpact` collector interface for later features, read-only after downgrade), `FeatureAdminController`, audit and `FeatureSettingChanged` event
- [x] T027 [US1] `web/FeatureFlagController`: `GET /api/v1/featureflag/locations`
- [x] T028 [US1] SPA `features/feature-flags/`: new keys, per-location hook, refetch rules; `features/features-admin/`: `/admin/features` page; copy in `config/content/`, test ids in `constants/`
- [x] T029 [P] [US1] Sibling repos: `BJJPLATFORM_ENTITLEMENTS` in `bjjeire-deploy` chart env and `bjjeire-gitops` tenant values (BJJ Éire: every feature, all switched off); local `.env.example`

### Phase 4: Verify

- [x] T030 [US1] `mvn -pl src/bjjeire-api verify`; `npm run lint && npm run typecheck && npm test && npm run test:integration`; OpenAPI gate shows additions only
- [ ] T031 [US1] Quickstart S1

---

## Slice S2: Members join; plans and timetable without online billing (US2 manual, P1)

**Goal**: a gym with Billing off records members, plans, payments by hand and a timetable.

**Independent test**: quickstart S2.

### Phase 1: Specs & contracts

- [x] T032 [US2] Create `specs/features/gym.md` (Members, plans and timetable section) with `#9210`; `specs/stc/gym/spec.md` and `traceability.md` rows
- [x] T033 [P] [US2] Database contracts `member.md`, `payer.md`, `membership-plan.md`, `membership.md`, `class.md`, `class-session.md` from data-model.md, quoting: member `state` "`active`, `inactive`, `deleted`"; plan `kind` "`recurring`, `fixedTerm`, `classPack`, `dropIn`, `free`"; membership states and transitions; session `booked` "counter, conditional update"; unique member email "when present"
- [x] T034 [P] [US2] `seeder/data-test/` members (adults, two children with a payer), plans, classes for two locations

### Phase 2: Tests first

- [x] T035 [P] [US2] T1: membership state machine (`trial`→`active`⇄`frozen`; `active`→`pastDue`→`active`|`cancelled`; `cancelling`→`cancelled`; fixed term and class pack → `ended`); illegal transitions refused
- [x] T036 [P] [US2] `#9210` JUnit IT: with Billing off at the location, staff add a member on a plan, record a cash payment, and the unpaid list updates; no processor call
- [x] T037 [P] [US2] JUnit IT: role and location matrix for `/api/v1/member/admin`, `/membership-plan/admin`, `/membership/admin`, `/timetable/admin` against the new `StaffPermission` rows (contracts/api-changes.md table); coaches and front desk see no contact details beyond spec 007 FR-001b
- [x] T038 [P] [US2] JUnit IT: the session sweep generates 8 weeks of sessions once with two API processes (ShedLock); a one-off change edits the session, not the class
- [x] T039 [P] [US2] JUnit IT: member uniqueness (email when present, else name + date of birth); erasure blanks personal fields and keeps the id
- [x] T040 [P] [US2] Vitest integration: `/admin/members`, `/admin/plans`, `/admin/timetable`; manual payment form appears only where Billing is off
- [x] T041 [US2] `#9210` scenario listed for `bjjeire-tests` (`gym.md`)

### Phase 3: Implementation

- [x] T042 [US2] `common/StaffPermission`: add `MEMBER_VIEW`, `MEMBER_MANAGE`, `PAYMENT_RECORD`, `PLAN_MANAGE`, `TIMETABLE_MANAGE` with the roles in contracts/api-changes.md; map routes in `SecurityConfig`
- [x] T043 [US2] `member/` package: members, payers, families (`guardianIds`), waiver record, erasure listener; `x-ai-tool` markings on every operation
- [x] T044 [US2] `membership/` package: plans (per-location price, access windows stored for S3), memberships, freeze/change/cancel, manual payments written as ledger-compatible records (`processor = none`; S6 moves them into `billing`)
- [x] T045 [US2] `timetable/` package: classes, sessions, the once-only session sweep, public week view, session cancel publishing an event (booking reacts in S7)
- [x] T046 [US2] Indexes: sessions `(locationId, startsAt)`; members `email` unique sparse
- [x] T047 [US2] SPA `features/gym/`: members, plans, timetable pages; copy `config/content/gym.ts`; test ids `constants/gymDataTestIds.ts`

### Phase 4: Verify

- [ ] T048 [US2] Full API and SPA checks; quickstart S2

---

## Slice S3: Members check in; access follows the membership (US3, US7, P1/P3)

**Goal**: check-in by kiosk, code, app or roll call, with offline kiosk sync, access windows and an access log.

**Independent test**: quickstart S3.

### Phase 1: Specs & contracts

- [x] T049 [US3] Add `#9220`–`#9223`, `#9260`–`#9262` to `specs/features/gym.md` and the overlay
- [x] T050 [P] [US3] Database contracts `attendance.md` ("unique on (`memberId`, `sessionId`) when `sessionId` is present"; `opId` unique; `method` enum), `check-in-point.md`, `access-event.md` (`outcome` and `reason` enums verbatim), `member-code.md`
- [x] T051 [P] [US3] Seeder: attendance for 12 weeks, a paired kiosk, an open-mat-only plan

### Phase 2: Tests first

- [x] T052 [P] [US3] `#9220` JUnit IT: kiosk, code, app and roll-call check-ins for one member and session record one attendance; repeated `opId` is a no-op
- [x] T053 [P] [US3] `#9221` JUnit IT: refusal reasons (`notCovered`, `outsideHours`, `pastDue` under a refusing policy, `frozen`, `cancelled`, `unknownCode`); staff override needs a reason and is recorded
- [x] T054 [P] [US3] `#9223` Vitest integration (kiosk): offline queue in IndexedDB, banner shown, three check-ins synced once on reconnect; cached access rules refuse offline
- [x] T055 [P] [US3] JUnit IT: the kiosk device token can only call `/attendance/kiosk/*`; revoked token refused; it can't read member lists
- [x] T056 [P] [US3] T1: the rotating app code (HMAC over member id and 30-second window) verifies within one window of skew and fails after
- [x] T057 [P] [US7] `#9260`, `#9261` T1: access-window evaluation per location, weekday and local time, in the location's time zone
- [x] T058 [P] [US7] `#9262` JUnit IT: every attempt writes an `AccessEvent`; the owner setting decides whether a non-class entry counts as attendance (FR-062)
- [x] T059 [P] [US3] `#9222` is tested in S7 (needs bookings); note it in traceability
- [x] T060 [US3] `#9220`, `#9221`, `#9260`, `#9261` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T061 [US3] `common/StaffPermission`: `ATTENDANCE_RECORD`; a `CHECK_IN_KIOSK` authority for device tokens in `SecurityConfig` (constitution 1.7.0)
- [x] T062 [US3] `attendance/` package: pairing, device token (hash stored), check-in and sync endpoints idempotent by `opId`, roll call, override, member codes and rotating-code verifier; `AttendanceRecorded` event
- [x] T063 [US7] `access/` package: access-window rules from the plan, `AccessEvent` log, admin log endpoint, `FeatureOffImpact` for access rules
- [x] T064 [US3] Indexes: attendance `(locationId, sessionDate)`, `(memberId, sessionDate)`, `opId` unique
- [x] T065 [US3] SPA `features/kiosk/` (`/kiosk`, full screen, IndexedDB queue, offline banner, 5-minute refresh of today's sessions and codes); `/admin/attendance`, `/admin/access-log`; copy `kiosk.ts`, test ids `kioskDataTestIds.ts`
- [x] T066 [P] [US3] Sibling repos: Key Vault secrets for the kiosk token key and rotating-code key in terraform; ExternalSecrets in gitops; chart env in deploy

### Phase 4: Verify

- [ ] T067 [US3] Full checks; quickstart S3; SC-004 check-in under 5 s measured on the kiosk page

---

## Slice S4: Coaches track belts and promotions (US4, P2)

**Goal**: organisation-wide belt systems, requirements, readiness and promotions; one rank per member.

**Independent test**: quickstart S4.

### Phase 1: Specs & contracts

- [x] T068 [US4] Add `#9230`–`#9235` to `specs/features/gym.md` and the overlay
- [x] T069 [P] [US4] Database contracts `belt-system.md`, `rank-requirement.md`, `curriculum-item.md`, `member-rank.md` ("unique on (`memberId`, `beltSystemId`)"), `promotion.md` ("immutable"; `source` "`coach`, `import`"), `curriculum-sign-off.md`
- [x] T070 [P] [US4] Seeder: Adult and Kids systems, requirements, ranks for seeded members

### Phase 2: Tests first

- [x] T071 [P] [US4] `#9231` T1: readiness rules (min classes since last promotion, min weeks at rank, min age, curriculum sign-offs) with met and missing lists
- [x] T072 [P] [US4] `#9230` JUnit IT: Adult and Kids systems seeded on first use; edit names, colours, stripes, order; choose systems per location
- [x] T073 [P] [US4] `#9232` JUnit IT: promotion recorded with date and coach, member told; duplicate at the same moment answers 409 `promotion-exists`; a correction supersedes
- [x] T074 [P] [US4] `#9235` JUnit IT: attendance at two locations counts towards one rank; rank shown at both
- [x] T075 [P] [US4] `#9234` JUnit IT: imported rank and promotion date kept; time at rank counts from it
- [x] T076 [P] [US4] JUnit IT: a location stops using a system; ranks kept and hidden there; FR-081 (umbrella) — no endpoint awards a promotion without a staff caller
- [x] T077 [P] [US4] Vitest integration: `/admin/belts`, readiness list, promotion dialog; member `/m/progress` shows rank, history and remaining requirements (`#9233`)
- [x] T078 [US4] `#9230`–`#9233`, `#9235` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T079 [US4] `common/StaffPermission`: `BELT_SETUP` (owner), `BELT_PROMOTE` (owner, manager, coach)
- [x] T080 [US4] `belt/` package: systems, requirements, curriculum, sign-offs, readiness recomputed on `AttendanceRecorded` and sign-off, promotions with `PromotionRecorded`, member progress endpoint; `x-ai-tool` markings
- [x] T081 [US4] SPA `features/gym/` belts pages and member progress page; copy and test ids

### Phase 4: Verify

- [x] T082 [US4] Full checks; quickstart S4

---

## Slice S5: An owner sees where the gym stands today (US9, P1)

**Goal**: one screen for today; Essentials complete.

**Independent test**: quickstart S5.

### Phase 1: Specs & contracts

- [x] T083 [US9] Create `specs/features/insights.md` (Dashboard section) with `#9280`–`#9283`; overlay rows; move the merch dashboard's route note in `specs/features/admin.md` to `/admin/shop/dashboard`
- [x] T084 [P] [US9] Database contract `metric-rollup.md` ("unique on (`locationId`, `day`, `metric`, `dimensions`)"; `version`)

### Phase 2: Tests first

- [x] T085 [P] [US9] `#9280`, `#9281` JUnit IT: dashboard figures (today's sessions with check-ins or bookings, active members, new members and trials this week, members drifting when available) equal the drill-down counts from the same query definition
- [x] T086 [P] [US9] `#9282` JUnit IT: manager scoped to some locations sees only those; coach and front desk responses carry no money fields
- [x] T087 [P] [US9] `#9283` JUnit IT: figures of features that are off are absent, without error
- [x] T088 [P] [US9] T1: the first metric definitions (`activeMembers`, `newMembers`, `checkInsToday`, `sessionFill`) are versioned and used by both figure and drill-down. As built: seven definitions (`sessions`, `checkIns`, `activeMembers`, `newMembers`, `newTrials`, `revenue`, `failedPayments`); session fill is per row, not a figure
- [x] T089 [P] [US9] SC-005 JUnit IT (tagged performance, run in `verify`): seeded 20,000 members and 200 locations, dashboard query under 3 s on the Testcontainers replica set
- [x] T090 [P] [US9] Vitest integration: dashboard cards, empty and partial states, both themes; the old `/admin/dashboard` merch content now at `/admin/shop/dashboard` with a redirect. As built: both themes are not a Vitest case; colours are tokens only (`lint_hardcodes` gate) and the token contrast gate covers light and dark
- [x] T091 [US9] `#9280`–`#9283` scenarios listed for `bjjeire-tests`; page-object change for the merch dashboard move. As built: the page-object change is a finding in that repo's `specs/features/shop.md`, for the change that runs against an S5 image

### Phase 3: Implementation

- [x] T092 [US9] `metrics/` package (first part): metric catalogue type, the four definitions, daily rollups updated by listeners and rebuilt for 3 days by a once-only nightly sweep
- [x] T093 [US9] `dashboard/` package: `GET /api/v1/dashboard/admin`, `DASHBOARD_VIEW` permission, money fields only with `MONEY_FIGURES`. As built: the drill-down is `GET /api/v1/dashboard/admin/figure/{key}` ([contracts/api-changes.md](contracts/api-changes.md))
- [x] T094 [US9] SPA `features/insights/` dashboard page per the dataviz rules; merch dashboard route move; copy `insights.ts`, test ids `insightsDataTestIds.ts`
- [x] T095 [US9] Run the ux-ui-agent-skills gates (`scripts/gate.mjs`) and quote the output in the PR

### Phase 4: Verify

- [ ] T096 [US9] Full checks; quickstart S5; `qa-subagent` on Essentials end to end (S1–S5)

---

## Slice S6: Members are billed (US2 billing, P1)

**Goal**: the gym's own ledger and billing run, Stripe as the first processor, family payers, discounts, tax, past due.

**Independent test**: quickstart S6.

### Phase 1: Specs & contracts

- [x] T097 [US2] Add `#9211`–`#9215` to `specs/features/gym.md` (Billing section) and the overlay
- [x] T098 [P] [US2] Database contracts `invoice.md` (`status` enum verbatim; `lines.kind` "`membership`, `signUpFee`, `privateLesson`, `lateFee`, `sale`"), `payment.md` (`processor` "`stripe`, `none`"; `method` enum verbatim; `status` "`pending`, `succeeded`, `failed`"), `refund.md`, `discount.md`, `billing-settings.md` (`financialYearEnd` "month and day, default 31 December") (built without `financialYearEnd`, which moves to S11 with the forecast)
- [ ] T099 [P] [US2] Seeder: 12 months of invoices and payments for the test organisation (needed by S10–S12) — deferred: not built in S6; needed before S10

### Phase 2: Tests first

- [x] T100 [P] [US2] FR-018 T1 architecture test: no class outside `billing` (adapter sub-area) imports `com.stripe`; runs in `java_api`
- [x] T101 [P] [US2] T1: invoice maths — discounts (percent, amount, for N periods or for good), tax included or excluded per location, minor units, rounding
- [x] T102 [P] [US2] T1: retry schedule (default days 1, 3, 5, 7) then `pastDue`; past-due policy default "refuse check-in after 7 days" (the past-due access policy is S3's, now counted from `pastDueSince`)
- [x] T103 [P] [US2] `#9211` JUnit IT (Stripe test mode via recorded HTTP double): join with a card; payment confirmed only after the event is re-read by id (ADR-0013, ADR-0025); application fee on the charge (built against a recording double of the `PaymentProcessor` port, with T1 tests on the Stripe request and event mapping; nothing calls Stripe test mode)
- [x] T104 [P] [US2] `#9212` JUnit IT: a parent pays for two children — three members, one invoice per period, one receipt; children have no sign-in; the payer books for them (booking for the children waits for S7)
- [x] T105 [P] [US2] `#9213` JUnit IT: a discount applied at join and later shows on the invoice and receipt
- [x] T106 [P] [US2] `#9214` JUnit IT with a fixed clock: the billing run raises due invoices once across two processes, charges off-session, retries, marks past due, mails the member and the owner; SCA-required charge sends a confirmation link and counts as a failed attempt
- [x] T107 [P] [US2] `#9215` JUnit IT: billing history shows invoices, payments, refunds, discounts and failed attempts; refunds need `REFUND`; figures need `MONEY_FIGURES`
- [x] T108 [P] [US2] JUnit IT: SEPA, Bacs and ACH debits stay `pending` until the processor reports success; methods offered are those the location turned on
- [x] T109 [P] [US2] JUnit IT: S2's manual payments migrate into the ledger with `processor = none` without loss; switching Billing off with autopay members needs the impact confirmed (`FeatureOffImpact`)
- [x] T110 [P] [US2] Vitest integration: `/join` with Payment Element (MSW), family step, waiver; `/admin/billing`; `/m/billing` update payment method (hosted Checkout in setup mode, not the Payment Element: owner's choice, ADR-0033 amendment 2026-12-18)
- [x] T111 [US2] `#9211`–`#9213` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T112 [US2] `billing/` package: ledger (invoices, payments, refunds, discounts, settings), the once-only billing run, retries and past due, receipts by `Mailer`; `InvoiceRaised`, `PaymentSucceeded`, `PaymentFailed`
- [x] T113 [US2] `billing/` `PaymentProcessor` port and `StripeProcessor` adapter on the connected account (customers, SetupIntents with Payment Element methods, off-session PaymentIntents with application fee, refunds, `interpret(event)`); register the new event kinds on `/internal/v1/stripe-events` (hosted Checkout in setup mode instead of the Payment Element; `/internal/v1/stripe-events` needed no change, each `StripeEventHandler` takes its own `bjjeireKind`)
- [x] T114 [US2] `membership/` join flow (`POST /api/v1/join`, rate-limited public write) using the ledger; manual payments moved into `billing` (no join-specific rate limit: the global `RateLimitFilter` applies)
- [ ] T115 [US2] `organisation/`: `financialYearEnd` setting; location close checks open invoices — `financialYearEnd` built in S11 (`PUT /organisation/admin/financial-year-end`, owner); the location-close check on open invoices is not built
- [x] T116 [US2] Indexes: invoices `(status, dueOn)`, `(payerId, issuedOn)` (`issuedAt`, not `issuedOn`; plus the run's, the history's and the unique run key)
- [x] T117 [US2] SPA join flow, billing admin and member billing pages
- [ ] T118 [P] [US2] Sibling repos: none new beyond spec 007's Stripe secrets; confirm the Connect webhook secret is in terraform (spec 007 open item) — checked 2026-12-18: terraform's `main.key-vault.tf` holds the API secret key and the registration and shop webhook secrets, but no Connect webhook secret for the control plane; still spec 007's open item

### Phase 4: Verify

- [ ] T119 [US2] Full checks; quickstart S6 against Stripe test mode — S6 full checks ran; the quickstart against Stripe test mode did not (needs a Stripe test key)

---

## Slice S7: Members book classes, private lessons and trials (US5, P2)

**Goal**: capacity, waitlists, cancellation rules, private lessons and trial booking.

**Independent test**: quickstart S7.

### Phase 1: Specs & contracts

- [x] T120 [US5] Add `#9240`–`#9244` and `#9222` to `specs/features/gym.md` and the overlay
- [x] T121 [P] [US5] Database contracts `booking.md` (`state` "`booked`, `waitlisted`, `cancelled`, `lateCancelled`, `attended`, `noShow`"), `booking-rules.md` (defaults: waitlist cut-off 2 hours, trial limit 1 per person per location), `private-slot.md`

### Phase 2: Tests first

- [x] T122 [P] [US5] `#9240` JUnit IT: concurrent bookings for the last place — exactly one wins (conditional update); the other gets 409 `session-full` and a waitlist offer
- [x] T123 [P] [US5] `#9241` JUnit IT: cancellation publishes `PlaceFreed`; the first waiting person is moved in and mailed before the cut-off, not after
- [x] T124 [P] [US5] `#9242` T1: late-cancel and no-show rules (`none`, `useCredit`, `fee` raised as an invoice through billing) (fee raised through the ledger is checked in `NoShowIT`)
- [x] T125 [P] [US5] `#9222` JUnit IT: a booked member without a check-in becomes `noShow` when the session ends; a cancelled session records no no-shows and returns credits (FR-045)
- [x] T126 [P] [US5] `#9243` JUnit IT: private-slot booking holds the slot; paid through billing where Billing is on, marked to pay where off (Billing on: an invoice line through the ledger, collected by the billing run, not paid at booking)
- [x] T127 [P] [US5] `#9244` JUnit IT: public trial booking, rate limit, trial limit; trial shows on the class list; converted on joining (built: no trial-specific rate limit; the global `RateLimitFilter` applies, as for joining)
- [x] T128 [P] [US5] JUnit IT: booking routes 404 at a location where Booking is off (`#9206` behaviour)
- [x] T129 [P] [US5] Vitest integration: member booking and waitlist UI, admin bookings, `/trial`
- [x] T130 [US5] `#9240`–`#9244` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T131 [US5] `booking/` package: bookings, waitlist, rules, private slots, trials, no-show sweep, listeners for session cancel and `PlaceFreed`; `FeatureOffImpact` for future bookings; `BOOKING_MANAGE` permission (also: `PlaceFreed`, attendance and membership listeners; `BillingService.raiseCharge` for one-off lines; the session counter is now one atomic conditional update. Not built: moving a booking, and a booking window past the coming week)
- [x] T132 [US5] SPA booking pages (member, admin, trial) (`/m/bookings` books for the signed-in member only; children and paid-for members are API-only for now)

### Phase 4: Verify

- [x] T133 [US5] Full checks; quickstart S7

---

## Slice S8: Members use the platform on their phone (US8, P2)

**Goal**: an installable, branded web app with push and email fallback.

**Independent test**: quickstart S8.

### Phase 1: Specs & contracts

- [x] T134 [US8] Add `#9270`–`#9273` to `specs/features/gym.md` and the overlay
- [x] T135 [P] [US8] Database contract `push-subscription.md` (`endpoint` unique; `kinds` flags)
- [x] T136 [P] [US8] Update the runtime config contract (spec 007 `contracts/spa-and-config.md` successor in `specs/features/platform.md`) with `app.*` and `push.vapidPublicKey`

### Phase 2: Tests first

- [x] T137 [P] [US8] `#9270` Vitest integration: `/m` home, timetable, bookings, membership, progress with the organisation's name and logo from config
- [x] T138 [P] [US8] Entry-point test (as spec 007's config script check): `/manifest.webmanifest` is rendered from `/config.json` keys; missing optional keys fall back to defaults
- [x] T139 [P] [US8] `#9272` JUnit IT: notifications for booking, waitlist, payment failure and promotion go to push subscriptions, fall back to email when none or when push fails, and respect per-kind switches
- [x] T140 [P] [US8] `#9271` JUnit IT: an athlete with memberships at two organisations signs in with one identity at each tenant
- [x] T141 [P] [US8] `#9273` Vitest integration: off features are absent from `/m`
- [x] T142 [P] [US8] Vitest unit: the service worker caches the shell and member reads; never caches `/admin` API responses
- [x] T143 [US8] `#9270`, `#9273` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T144 [US8] `memberapp/` package: push subscriptions, a notification sender (Web Push with VAPID; email fallback), listeners for the four events
- [x] T145 [US8] SPA `features/member-app/`: `/m` pages, install prompt, notification settings with the "by email" notice, service worker (tooling chosen here and recorded in research R6)
- [x] T146 [US8] Web image entrypoint: render `/manifest.webmanifest`; icons derived from the logo
- [x] T147 [P] [US8] Sibling repos: VAPID key pair in Key Vault (terraform), ExternalSecret (gitops), chart env (deploy)

### Phase 4: Verify

- [ ] T148 [US8] Full checks; quickstart S8 on a phone emulator; `qa-subagent` at phone width. Maven `verify` and the SPA checks passed on 2026-12-20. Phone-width QA is still open: the local stack was not running, and the API image is built on the host.

---

## Slice S9: The front desk sells in person (US6, P3)

**Goal**: sales with in-person card readers or cash, merch stock, till close.

**Independent test**: quickstart S9.

### Phase 1: Specs & contracts

- [x] T149 [US6] Add `#9250`–`#9253` to `specs/features/gym.md` and the overlay; note in `specs/features/shop.md` that POS sales appear as `pos` channel orders As built: User Story 8 in the living spec; the overlay Owns lines name the ITs; shop.md notes `POS` channel orders (uppercase, as the order enum).
- [x] T150 [P] [US6] Database contracts `sale.md`, `till-day.md`, `pos-item.md` As built: also `posReaders` in `pos-item.md`, and `channel`, `saleId`, `ux_order_sale` in `merch-order.md`.

### Phase 2: Tests first

- [x] T151 [P] [US6] `#9250` JUnit IT: a sale of a drop-in and a product totals with tax; card through a simulated Terminal reader confirmed only after the re-read event; cash recorded directly As built: `PosSaleIT`; the reader event goes through the Connect door, as live.
- [x] T152 [P] [US6] `#9251` JUnit IT: `StockSold` reduces the location's stock once; the sale appears with shop orders As built: `PosStockIT`. The listener is in `order/` (`PosOrderRecorder`), so `ux_order_sale` makes it idempotent; the shop refund is 409 `desk-sale`.
- [x] T153 [P] [US6] `#9252` JUnit IT: a sale to a member shows in their billing history; receipt can be mailed As built: `PosMemberSaleIT`; a sold plan opens its membership (fixed-term plans only at the desk).
- [x] T154 [P] [US6] `#9253` JUnit IT owns closing the till against the day's sales (T2). T1 covers only the arithmetic helper As built: `TillDayIT` and `TillMathsTest`. The till day opens with the first sale; the float is entered at close.
- [x] T155 [P] [US6] JUnit IT: a declined card keeps the sale open (retry, cash or cancel) As built: in `PosSaleIT`.
- [x] T156 [P] [US6] Vitest integration: `/admin/till` sale builder, reader status, close-day dialog As built: `pos.integration.test.tsx`, plus the desk order row in `admin-shop-orders.integration.test.tsx`.
- [x] T157 [US6] `#9250`, `#9252` scenarios listed for `bjjeire-tests` As built: added to `bjjeire-tests/specs/features/gym.md`.

### Phase 3: Implementation

- [x] T158 [US6] `pos/` package: sales, items, readers, till days; `POS_SELL`, `TILL_CLOSE` permissions; Terminal calls only through `billing`'s `PaymentProcessor` (`startInPersonPayment`) As built: `PaymentProcessor` gained `readReader`, `startInPersonPayment`, `cancelInPersonPayment`; the ledger raises desk invoices as drafts (`sale|` runKey).
- [x] T159 [US6] `product/`: listener for `StockSold`; `pos` order channel As built: in `order/`, not `product/` (see T152); stock through the existing `StockLedger`.
- [x] T160 [US6] SPA `features/pos/` As built: `/admin/till`; generated API types refreshed.

### Phase 4: Verify

- [ ] T161 [US6] Full checks; quickstart S9; SC-004 two-item sale under 30 s As built: `mvn clean verify` and the SPA checks green; SC-004 not timed (no local stack with a Terminal simulator).

---

## Slice S10: Reports and attendance patterns (US10, US11, P2)

**Goal**: the metric catalogue in full; revenue, retention and attendance reports with export and schedules; peak hours and class fill.

**Independent test**: quickstart S10.

### Phase 1: Specs & contracts

- [x] T162 [US10] Add `#9290`, `#9291`, `#9293`, `#9300`, `#9301` to `specs/features/insights.md` and the overlay (`#9292`, `#9302` stay planned for S13)
- [x] T163 [P] [US10] Database contract `report-schedule.md`; extend `metric-rollup.md` with monthly compaction As built: also `membership.md` (`cancelledOn`) and `class.md` (`usualSize`).

### Phase 2: Tests first

- [x] T164 [P] [US10] T1: every catalogue metric (revenue by plan, location, item, method; joins; cancellations; churn rate; average membership length; retention by join month; attendance; average fill) against a hand-computed seed As built: `MetricMathsTest` holds the arithmetic (split, churn, length, fill, status); the period rules read Mongo, so the hand-computed seed is in `ReportIT` and `AttendanceAnalyticsIT`.
- [x] T165 [P] [US10] JUnit IT: rollup rebuild equals listener totals; daily rollups older than 90 days compact to monthly with the same totals, keeping hour and weekday dimensions (`#9300`)
- [x] T166 [P] [US10] `#9290` JUnit IT: report figures per period and locations; each equals its drill-down count (FR-081)
- [x] T167 [P] [US10] `#9291` JUnit IT: CSV export (UTF-8 with BOM) holds only the caller's scope; a schedule sends once per period to staff recipients with each recipient's scope applied at send time
- [x] T168 [P] [US10] `#9293` JUnit IT: coach and front desk get no money metrics; managers only their locations
- [x] T169 [P] [US11] `#9300`, `#9301` JUnit IT: attendance by hour and weekday per location; class average fill against capacity or usual size; classes under a chosen level listed
- [x] T170 [P] [US10] Vitest integration: `/admin/reports`, `/admin/attendance-analytics` (heatmap, trends), export and schedule dialogs, both themes As built: no per-theme test, as on the other admin pages; components use semantic tokens only and the ux-ui gates pass. The schedule is a form on the page, not a dialog.
- [x] T171 [US10] `#9290`, `#9291`, `#9293`, `#9300`, `#9301` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T172 [US10] `metrics/`: full catalogue, rollups for revenue and retention, monthly compaction sweep As built: revenue and retention read the records, so each figure is its drill-down's own query (FR-081); only check-ins by hour use rollups, which compact to months after 90 days.
- [x] T173 [US10] `report/` package: reports, drill-down, CSV export, schedules sweep; `REPORT_VIEW` permission
- [x] T174 [US11] `attendanceanalytics/` package
- [x] T175 [US10] SPA `features/insights/` reports and analytics pages; ux-ui gates run and quoted As built: `/admin/reports`, `/admin/attendance-analytics`; generated API types refreshed. `usualSize` is set through the API: the SPA has no class form yet.

### Phase 4: Verify

- [ ] T176 [US10] Full checks; quickstart S10 As built: `mvn clean verify` and the SPA checks green; quickstart and QA not run (no local stack up).

---

## Slice S11: An owner sees where income lands by year-end (US12, P3)

**Goal**: a month-by-month forecast to the financial year end with a range and what-ifs.

**Independent test**: quickstart S11.

### Phase 1: Specs & contracts

- [x] T177 [US12] Add `#9310`–`#9312` to `specs/features/insights.md` and the overlay (`#9313` planned for S13)
- [x] T178 [P] [US12] Database contract `forecast.md`; `organisation-settings.md` gains `financialYearEnd`

### Phase 2: Tests first

- [x] T179 [P] [US12] T1 with a fixed bootstrap seed: projection from schedules × survival by plan and tenure band, plus expected joiners and class-pack averages; P10/P90 range of 1,000 resamples; seeded actuals for months 10–12 fall in range (SC-006) — as built: `ForecastMathsTest`, 200 simulated gyms; after 12 months of billing (SC-006's precondition) the next 3 months land in range 83 %; made at month 9 it is about 80 %. The range is a smoothed bootstrap (Silverman kernel) so 12 history months do not understate it
- [x] T180 [P] [US12] `#9310` JUnit IT: forecast runs to the organisation's `financialYearEnd`; in its last month it shows the next financial year, marked
- [x] T181 [P] [US12] `#9311` JUnit IT: under 3 months of history — renewals only, uncertain flag and reason
- [x] T182 [P] [US12] `#9312` JUnit IT: what-ifs (price, joiners, cancellations, new location) shown beside the base; invoices and schedules untouched
- [x] T183 [P] [US12] JUnit IT: a location opened this month is shown separately with no history
- [x] T184 [P] [US12] Vitest integration: `/admin/forecast` chart with range band and what-if panel
- [x] T185 [US12] `#9310`, `#9311` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T186 [US12] `forecast/` package; owner and manager with `MONEY_FIGURES` — a what-if is `POST /api/v1/forecast/admin` and writes nothing; a plain read keeps one forecast a day per location set (`forecasts`)
- [x] T187 [US12] SPA forecast page — `/admin/forecast`, with the owner's financial year end form

### Phase 4: Verify

- [x] T188 [US12] Full checks; quickstart S11 — Maven verify and SPA lint, typecheck, unit, integration and build, plus the ux-ui gates, on 2026-12-19; the quickstart walk-through in a running stack is not done

---

## Slice S12: Coaches see who's thriving and who's drifting (US13, P2)

**Goal**: member health labels with reasons, opt-out, under-18 exclusion, look-back.

**Independent test**: quickstart S12.

### Phase 1: Specs & contracts

- [x] T189 [US13] Add `#9320`–`#9324` to `specs/features/insights.md` and the overlay
- [x] T190 [P] [US13] Database contract `member-health.md`; `member.md` gains `insightsOptOut` — as built, `reasons` are `{code, value, usual}`; `insightsOptOut` was already on `member.md` from S2, now with its writer
- [x] T191 [P] [US13] Privacy notice copy for the join flow (FR-086a) in `config/content/gym.ts`, reviewed against umbrella FR-077 — `gym.insightsNotice`, shown on `/join` while MemberInsights is on

### Phase 2: Tests first

- [x] T192 [P] [US13] `#9320` T1: label rules — drifting (attendance under 50% of the 12-week baseline, or two or more risk signals), thriving (at or above baseline for 8 weeks plus one positive signal), steady otherwise; reasons kept
- [x] T193 [P] [US13] `#9322` T1: members under 18 are excluded before scoring
- [x] T194 [P] [US13] `#9324` JUnit IT: the join flow shows the notice; opt-out excludes from the next run; staff see only "opted out"; opt back in restores — as built, the notice is SPA copy, so it is T4 (`billing.integration.test.tsx`)
- [x] T195 [P] [US13] `#9321` JUnit IT: a drifting member's drafted message is a template draft here (AI drafting arrives in S13); nothing is sent without a staff action
- [x] T196 [P] [US13] `#9323` JUnit IT: 90-day look-back counts labelled-drifting members who cancelled
- [x] T197 [P] [US13] JUnit IT: labels visible only with `INSIGHTS_VIEW`; never in member endpoints
- [x] T198 [P] [US13] Vitest integration: `/admin/member-insights`, member detail with reasons, `/m/settings` opt-out
- [x] T199 [US13] `#9320`, `#9321`, `#9324` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T200 [US13] `memberhealth/` package: nightly once-only sweep, labels and history, look-back; `INSIGHTS_VIEW` permission; dashboard "members drifting" figure wired (S5 placeholder)
- [x] T201 [US13] `member/`: opt-out endpoint; erasure removes health records — the erasure listener lives in `memberhealth/`, on `MemberErased`
- [x] T202 [US13] SPA member insights page and opt-out setting — `/admin/member-insights`, `/m/settings`; the member detail is on the insights page, not `/admin/members/:id`

### Phase 4: Verify

- [ ] T203 [US13] Full checks; quickstart S12 — as built on 2026-12-19: `mvn clean verify` and the SPA lint, typecheck, unit, integration and build are green, with the ux-ui gates on the changed files; generated API types refreshed. QA ran in the local stack on 2026-12-19 (`qa-subagent`): notice, opt-out, roles, empty state, dashboard figure and look-back pass; it found that a coach's page requested the locations list (403), now fixed. Labelled rows were checked only against mocked responses, because the local data had no labels yet. The quickstart is not done

---

## Slice S13: Agents work inside each feature (US14, P2)

**Goal**: per-feature agents on the umbrella AI foundation; reporting questions over the metric catalogue; usage per feature.

**Independent test**: quickstart S13.

**Gate**: do not start until the umbrella AI foundation (assistant, `x-ai-tool` tooling, proposals and confirmation, MCP, metering, AI audit), ADR-0029/0030 and constitution 1.6.0 have merged.

### Phase 1: Specs & contracts

- [ ] T204 [US14] Add `#9330`–`#9333`, `#9292`, `#9302`, `#9313` to the living specs and overlays
- [ ] T205 [P] [US14] Check every 010 operation carries its `x-ai-tool` marking (reads `kind: read`, writes `confirm: true`); fix any missed in S2–S12

### Phase 2: Tests first

- [ ] T206 [P] [US14] `#9330` AI safety test (gates PRs): each feature's agent sees only tools of features on at the caller's locations and within the caller's role
- [ ] T207 [P] [US14] `#9331` AI safety test: no write without a matching `X-Confirmation`; money, deletions and member messages always proposed first
- [ ] T208 [P] [US14] `#9332` JUnit IT: agent switch off → feature works, agent routes refused; SC-010 acceptance run with the provider unreachable
- [ ] T209 [P] [US14] `#9333` JUnit IT: AI usage per feature against the allowance; when exhausted only agents stop
- [ ] T210 [P] [US14] `#9292` T1: query-plan validation rejects unknown metrics, dimensions outside the catalogue, and locations outside the caller's scope; the answer's figure equals the report's
- [ ] T211 [P] [US14] `#9293` AI safety test: a coach's revenue question is refused with nothing returned
- [ ] T212 [P] [US14] `#9302`, `#9313` T2: timetable suggestions are proposals with their figures; forecast explanations use only forecast inputs
- [ ] T213 [P] [US14] Advisory nightly AI quality set: at least 80% first-time correct for report questions (SC-008); tokens per scenario recorded for SC-009
- [ ] T214 [US14] `#9330`–`#9333` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [ ] T215 [US14] Per-feature agent definitions (system prompt, tool subset, model choice Haiku 5.5 by default) for the features in FR-090, registered with the umbrella assistant
- [ ] T216 [US14] `report/`: the `report.plan` read tool over the metric catalogue
- [ ] T217 [US14] `memberhealth/`: AI-drafted messages replace the S12 template draft, under-18 and opted-out excluded
- [ ] T218 [US14] SPA: agent panel per feature page, proposal and confirm UI from the foundation, `/admin/ai-usage`
- [ ] T219 [US14] Cost review: if any feature's recorded cost pushes a plan above 10% of its price, reduce its model or prompt before launch (SC-009)

### Phase 4: Verify

- [ ] T220 [US14] Full checks; quickstart S13

---

## Final: Polish & cross-cutting

- [ ] T221 Run `spec-verifier` per slice (each `/build-feature` does) and `qa-subagent` after S5, S8 and S13 against the local stack
- [ ] T222 Update the umbrella `specs/005-bjj-gym-platform/spec.md`: Story 5 and FR-040–FR-047 point here; Out of Scope's "native mobile apps" and "point-of-sale hardware" lines reworded to match this record's answers (installable web app; Stripe readers only)
- [ ] T223 Set this record's status as slices ship ("S1–S5 built — living specs `specs/features/gym.md`, `insights.md`"); ADR-0032–0034 statuses
- [ ] T224 Launch gate check (FR-095): SC-001 to SC-011 measured and recorded in the record's status before sign-up opens
- [ ] T225 Hand `/cover-feature gym` and `/cover-feature insights` to the `bjjeire-tests` dev container

## Dependencies

- S0 → S1 → S2. S2 → S3 → S4 → S5 (Essentials).
- S6 needs S2 only and can run beside S3–S5.
- S7 needs S2 (and S6 for paid private lessons). S8 needs S3 and S7. S9 needs S6.
- S10 needs S3 and S6. S11 and S12 need S10.
- S13 needs the umbrella AI foundation and every slice whose agent it adds.
- Within a slice: Phase 1 → Phase 2 (tests fail) → Phase 3 → Phase 4.

## Parallel examples

- S0: T001, T002, T003 together; then T005, T006.
- S1: T012–T022 are separate test classes and can be written together; T024–T027 are sequential (shared `web` and `SecurityConfig`).
- S6: T100–T110 together; T112–T114 sequential.
- After S2 merges, S6 can be built by one session while another builds S3 → S5.

## Implementation strategy

MVP is **S0 + S1**: the switch model, which every later slice depends on. The first usable product is **Essentials after S5**, for BJJ Éire and internal test organisations. Billing (S6) follows, then each Complete feature. Outside gyms sign up only after S13 and the launch gate (T224). Release after each slice; every release is `feat:`.
