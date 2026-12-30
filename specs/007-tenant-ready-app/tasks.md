---
description: "Tasks for sub-record 007: tenant-ready app"
---

# Tasks: Tenant-Ready App

**Input**: `specs/007-tenant-ready-app/` (spec, plan, research, data-model, contracts, quickstart)

**Prerequisites**: spec.md, plan.md

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story id (US1 … US7)
- Name the feature package or folder. Give an exact file path only when the path is itself a contract, and derive the rest from the code while building

## Path Conventions

- API: `src/bjjeire-api/src/main/java/com/bjjeire/api/<feature>/`
- SPA: `src/bjjeire-app/src/features/<feature>/`
- Seeder (test dataset): `seeder/data-test/<entity>/`
- Acceptance: `bjjeire-tests` (separate PR unless the change is test-only)
- Sibling repos (`bjjeire-gitops`, `bjjeire-deploy`): edit from here, never apply or push

## How to build this list

Six slices, each one pull request built with `/build-feature specs/007-tenant-ready-app/spec.md`, in the order below (research R1). Each slice repeats the template's four phases: specs and contracts, failing tests, implementation, verify. Do not start a slice's implementation before its tests fail for the right reason. Each slice leaves `main` releasable.

| Slice | Stories | Scenarios | Release |
|---|---|---|---|
| 1. Rename | US7 | `#9160`–`#9162` | `feat!:` |
| 2. Runtime config and branding | US5 | `#9140`–`#9142` | `feat:` |
| 3. Several copies | US6 | `#9150`–`#9152` | `feat:` |
| 4. Organisation, locations, data move | US2, US4 (data) | `#9110`–`#9113`, `#9130`, `#9050` | `feat:` |
| 5. Staff issuer and roles | US1, US4 (owner, athletes) | `#9101`–`#9107`, `#9131`–`#9133` | `feat!:` |
| 6. Payments on the organisation's account | US3 | `#9120`–`#9125`, `#9051` | `feat:` |

---

## Slice 1: Competitions are simply "competitions" (US7, P3)

**Goal**: one name for the competition feature; the old address and flag name are gone.
**Independent test**: every existing competition, sign-up and result test passes under the new names; `/api/v1/bjjeire-competition` answers as an unknown address; the flag list shows `Competitions`.

### Phase 1: Specs & contracts

- [x] T001 [US7] Update `specs/features/competitions.md`: the BJJ Éire section becomes the competition feature itself; routes `/api/v1/competition/**`; flag `Competitions`; note that stored collections keep `BjjEireCompetition` and `BjjEireCompetitionRegistration` (research R2)
- [x] T002 [P] [US7] Update `specs/database-contracts/bjjeire-competition.md` and `bjjeire-competition-registration.md`: Java types renamed, collection names unchanged, and why (the archived `Competition` collection, spec 006 T056)
- [x] T003 [P] [US7] Add `#9160`–`#9162` to `specs/stc/competitions/spec.md` with their **Owns** tiers (`#9160` T6, `#9161` T2, `#9162` T2) and rows in `traceability.md`; record the platform ranges `#9101`–`#9162` in `specs/stc/README.md` (research R12)
- [x] T004 [P] [US7] Add the rename's lines to `contracts/openapi-accepted-breaks.txt` (removed `/api/v1/bjjeire-competition/**` paths, renamed `BjjEireCompetition*` schemas)

### Phase 2: Tests first

- [x] T005 [P] [US7] `#9161` JUnit IT in `registration` or `competition` tests: `GET`, `POST` on `/api/v1/bjjeire-competition` and a sub-path answer exactly as `/api/v1/no-such-route` does (same status and problem type, anonymous and signed in), following `RetiredDirectoryIT`
- [x] T006 [P] [US7] `#9162` JUnit IT: `GET /api/v1/featureflag` returns `Competitions` and `Merch`, and no `BjjEireCompetitions` key
- [x] T007 [P] [US7] `#9162` Vitest unit test in `src/bjjeire-app/src/config/__tests__/`: the feature-flag schema reads `Competitions`, and a response carrying only `BjjEireCompetitions` leaves competitions off (fail closed)
- [x] T008 [US7] `#9160` scenario listed for `bjjeire-tests` (`specs/features/competitions.md`): the competition pages, sign-up and admin tasks work with no "BJJ Éire competition" wording in program-facing names; its API client moves to `/api/v1/competition`

### Phase 3: Implementation

- [x] T009 [US7] Rename package `bjjeirecompetition` → `competition` and classes `BjjEireCompetition*` → `Competition*` (keep `@Document("BjjEireCompetition")`); update every importer in `registration`, `order`, `account`, `seeder`, `config`, `common`, `audit` and their tests
- [x] T010 [US7] `ApiRoutes.BJJEIRE_COMPETITION` → `ApiRoutes.COMPETITION` (`/api/v1/competition`); controllers in `competition` and `registration`; `SecurityConfig` and `ReadOnlyModeFilter` patterns; the old prefix has no rule of its own
- [x] T011 [US7] Feature flag `BjjEireCompetitions` → `Competitions` in the API flag enum, `application.yml` (`FEATURE_COMPETITIONS`), `docker-compose*.yml` and `.env.example`-style docs that name it
- [x] T012 [US7] Regenerate `src/bjjeire-app/src/types/generated/api.ts` (memory: reorder the IT export to the running API's order, then Prettier)
- [x] T013 [US7] SPA: `features/bjjeire-competitions` → `features/competitions`, `features/bjjeire-competition-admin` → `features/competition-admin`, pages and `config/features.ts`; test-id constant names change, **test-id values stay**; route constants and MSW handlers move to `/api/v1/competition`
- [x] T014 [P] [US7] Seeder: rename the seeder's competition types and folders only if code-facing; `seeder/data-test/bjjeire-competitions/` keeps its name if the seeder maps it to the unchanged collection
- [x] T015 [P] [US7] Sibling repos: `bjjeire-gitops` and `bjjeire-deploy` values `FEATURE_BJJEIRECOMPETITIONS` → `FEATURE_COMPETITIONS`; `bjjeire-tests` API client route

### Phase 4: Verify

- [x] T016 [US7] `mvn -pl src/bjjeire-api verify`; `npm run lint && npm run typecheck && npm test && npm run test:integration` in `src/bjjeire-app`
- [x] T017 [US7] OpenAPI gate reports only the lines in `contracts/openapi-accepted-breaks.txt`; Pact interactions renamed; `rg -i 'bjjeire-?competition' src/` finds only the `@Document` names, the collection constants and test-id values

**Checkpoint**: release as `feat!:` with the rename and its accepted breaks.

---

## Slice 2: One release serves every organisation, under its own name (US5, P2)

**Goal**: name, logo and public settings come from runtime config; one image for every organisation.
**Independent test**: the same frontend image shows two different names under two settings; a missing setting stops the site with a clear error.

### Phase 1: Specs & contracts

- [x] T018 [US5] Create `specs/features/platform.md` (living spec for the platform behaviour in this record) with `#9140`–`#9142`, and their sections in `specs/stc/platform/spec.md` and `traceability.md` (`#9140` T6, `#9141` T3, `#9142` T3 and T2)
- [x] T019 [P] [US5] Describe `/config.json` in `specs/stc/platform/contract.yaml` once served (keys and `APP_*` sources per `contracts/spa-and-config.md`; no secret)

### Phase 2: Tests first

- [x] T020 [P] [US5] `#9142` Vitest unit test for `config/env.ts`: a fetched config missing `organisationName` or with an invalid URL is rejected; without `/config.json` it falls back to `import.meta.env`
- [x] T021 [P] [US5] `#9142` Vitest integration test: the app boot renders the configuration error page and nothing else when `/config.json` is invalid (MSW `onUnhandledFrame: 'error'`)
- [x] T022 [P] [US5] `#9141` Vitest integration test: header, document title and footer contact use `organisationName`, `logoUrl` and `contactEmail` from config; copy with `{orgName}` is filled
- [x] T023 [P] [US5] `#9142` JUnit IT: outside the `local` profile the API refuses to start without `bjjeire.organisation.name`, `.slug` or `.public-url` (context fails with a message naming the property)
- [x] T024 [P] [US5] `#9140` JUnit IT: order and sign-up mails use the configured sender name and organisation name, and Stripe return URLs use `bjjeire.organisation.public-url`
- [x] T025 [P] [US5] T1 guard: a Vitest unit test fails if any `src/**/*.tsx` or `config/content/*.ts` outside tests contains the literal "BJJ Éire" or `bjjeire.com` (SC-007); allow-list only the test data
- [x] T026 [US5] `#9140` scenario listed for `bjjeire-tests` (`specs/features/platform.md`)

### Phase 3: Implementation

- [x] T027 [US5] Caddy: serve `/config.json` (no cache, `application/json`) from the repo-root `Caddyfile`; render it at container start from `APP_*` variables in `src/bjjeire-app/Dockerfile` (an entrypoint step; refuse to start if a required variable is missing)
- [x] T028 [US5] `main.tsx` fetches `/config.json` before rendering; `config/env.ts` validates it with the existing Zod schema plus `organisationName`, `logoUrl`, `faviconUrl`; the error page uses `config/content/` copy
- [x] T029 [US5] Replace every user-visible "BJJ Éire" in `config/content/`, components, `index.html` meta, `site.webmanifest`, `robots.txt` and `sitemap.xml` with config or neutral defaults set at runtime
- [x] T030 [US5] API: `bjjeire.organisation.{slug,name,public-url,mail-sender-name,contact-email}` in `BjjEireProperties` with start-up validation; mails and Stripe return URLs read them
- [x] T031 [P] [US5] Sibling repos: `bjjeire-deploy` frontend chart env for `APP_*`; `bjjeire-gitops` values with the placeholder name "BJJ Éire"; drop the `VITE_APP_*` build args from the image workflow and ADR-0026's migration note

### Phase 4: Verify

- [x] T032 [US5] `npm run lint && npm run typecheck && npm test && npm run test:integration && npm run build`; `mvn -pl src/bjjeire-api verify`
- [x] T033 [US5] Quickstart slice 2: same image, two `APP_ORGANISATION_NAME` values, two names; a missing variable stops the container

**Checkpoint**: ADR-0006 superseded in practice; update its status line to point at this slice.

---

## Slice 3: The platform stays correct on several copies (US6, P2)

**Goal**: scheduled work runs once, private reads are never cached, and every signal carries the tenant.
**Independent test**: two app instances racing a due sweep run it once; a changed sign-up is read fresh; logs and metrics carry `tenant`.

### Phase 1: Specs & contracts

- [x] T034 [US6] Add `#9150`–`#9152` to `specs/features/platform.md`, `specs/stc/platform/spec.md` and `traceability.md` (`#9150` T2, `#9151` T1 and T2, `#9152` T2)
- [x] T035 [P] [US6] `specs/database-contracts/shed-lock.md`: ShedLock's collection, owned by the library, never read by feature code

### Phase 2: Tests first

- [x] T036 [P] [US6] `#9150` T1 guard: every `@Scheduled` method in `com.bjjeire.api` also has `@SchedulerLock` with a `lockAtMostFor` (fails today on `HoldSweep`, `OrderHoldSweep`, `FinancialRecordsSweep`, `AccountInactivitySweep`, `EventPublicationSweep`)
- [x] T037 [P] [US6] `#9150` JUnit IT: two `LockProvider`-sharing invocations of a due `HoldSweep` at the same instant release the hold once, ask Stripe once, and send no mail (`RecordingMailer` stays empty)
- [x] T038 [P] [US6] `#9151` T1 guard: only the allow-listed public-read classes call `ApiCache.getOrCreate`; other classes may only evict (research R5)
- [x] T039 [P] [US6] `#9151` JUnit IT: after a sign-up or order changes, the next admin and account read returns the change
- [x] T040 [P] [US6] `#9152` JUnit IT: a request's log line carries `tenant`; `GET /metrics` on the metrics port shows `tenant="<slug>"` on HTTP metrics; the OpenTelemetry resource has `bjjeire.tenant`

### Phase 3: Implementation

- [x] T041 [US6] Add `shedlock-spring` and `shedlock-provider-mongo` to `src/bjjeire-api/pom.xml`; a `SchedulerLockConfig` in `config` with the Mongo provider and `@EnableSchedulerLock`; annotate the five sweeps with names and `lockAtMostFor` above their worst case
- [x] T042 [US6] Move any private-read `getOrCreate` call to an evict-only path (verify `RegistrationSupport`, `RegistrationServiceImpl`, `StockLedger`)
- [x] T043 [US6] `bjjeire.tenant` property: common Micrometer tag, `otel.resource.attributes`, and a `tenant` field in the structured log layout
- [x] T044 [P] [US6] `bjjeire-gitops`: `tenant` Grafana variable and per-tenant alert labels (follow-up PR there)

### Phase 4: Verify

- [x] T045 [US6] `mvn -pl src/bjjeire-api verify` passed (383 unit, 511 integration, 1 skipped). The quickstart `docker compose up --scale api=3` stays unverified: `api` sets `container_name: api` and a fixed host port, so Compose cannot scale it, and the API image is built outside this workspace.

---

## Slice 4: An organisation has locations; BJJ Éire's data moves without loss (US2, US4 data half, P1)

**Goal**: organisation settings and locations exist; every location-owned record names its location; the move loses nothing.
**Independent test**: counts equal before and after the move; a second run changes nothing; a competition in another time zone shows its day in that zone.

### Phase 1: Specs & contracts

- [x] T046 [US2] Add `#9110`–`#9113`, `#9130`, `#9050` to `specs/features/platform.md`, `specs/stc/platform/spec.md` and `traceability.md`
- [x] T047 [P] [US2] New `specs/database-contracts/organisation-settings.md` and `location.md` per `data-model.md`: `slug` "lower-case letters, digits and `-`, 3–40; immutable after creation"; `name` "1–80"; `paymentMode` `CENTRAL` | `PER_LOCATION`, default `CENTRAL`; location `name` "1–80, unique per organisation (case-insensitive)", `country` ISO 3166-1 alpha-2 required, `timeZone` valid IANA id, `currency` ISO 4217, `state` `OPEN` | `CLOSED`, index `ux_location_name`
- [x] T048 [P] [US2] Add `locationId` to `bjjeire-competition.md` (required), `bjjeire-competition-registration.md` (copied from the competition), `product.md` (required), `merch-order.md` (one per order)
- [x] T049 [P] [US2] Add `contracts/api-changes.md` slice 4 routes to `specs/stc/platform/contract.yaml` once served
- [x] T050 [P] [US2] Seeder test dataset: `seeder/data-test/organisation/`, `seeder/data-test/locations/` (Ireland, `Europe/Dublin`, EUR, and a second location in another zone for `#9111`), and `locationId` on competitions, sign-ups, products and orders, with `_template.json` files

### Phase 2: Tests first

- [x] T051 [P] [US2] `#9110` JUnit IT: an owner adds, edits and lists locations; invalid country, time zone or currency is refused with field errors; duplicate name (case-insensitive) 409
- [x] T052 [P] [US2] `#9111` JUnit IT and Vitest integration test: a competition hosted in a non-Irish location shows its day and sign-up close in that location's zone in the API DTO and on the competition page
- [x] T053 [P] [US2] `#9112` JUnit IT: closing a location with a competition still to come or a paid unsent order is 409 `urn:bjjeire:location-in-use`; once clear it closes, keeps its history, and new competitions or products there are refused
- [x] T054 [P] [US2] `#9113` JUnit IT: creating a competition requires a `locationId` of an open location; the DTO returns it
- [x] T055 [P] [US4] `#9130` JUnit IT: on the seeded dataset the start-up move creates the organisation and one location, sets `locationId` everywhere, and counts of competitions, divisions, sign-ups, results, accounts, products and orders are equal before and after; a second run changes nothing
- [x] T056 [P] [US4] `#9050` JUnit IT: products belong to a location; checkout refuses a basket spanning two locations
- [x] T057 [P] [US2] Vitest integration tests for the locations page (`/admin/locations`) and the competition form's hosting-location field
- [x] T058 [US2] `#9110`, `#9111`, `#9113`, `#9130`, `#9050` scenarios listed for `bjjeire-tests` (`specs/features/platform.md`)

### Phase 3: Implementation

- [x] T059 [US2] New `organisation` package: `OrganisationSettings`, `Location`, repositories, services, `LocationGuard`, controllers per `contracts/api-changes.md` slice 4; indexes in `MongoIndexInitializer`; register collections in `MongoIntegrationTest.resetPersistentState()`
- [x] T060 [US2] `locationId` on `Competition`, sign-ups, `Product`, `MerchOrder`; commands require it; checkout enforces one location per order
- [x] T061 [US2] Replace fixed `Europe/Dublin` (`common.DublinTime` callers) with the hosting location's zone for competition days and sign-up deadlines
- [x] T062 [US4] Idempotent start-up move (research R8) in `organisation`, logging counts before and after; `bjjeire.bootstrap.location.*` properties
- [x] T063 [US2] SPA `features/organisation`: locations page, hosting-location select in the competition and product forms; copy in `config/content/`, test ids in `src/constants/`
- [x] T064 [US2] Regenerate `api.ts`; update MSW handlers and factories

### Phase 4: Verify

- [ ] T065 [US2] `mvn -pl src/bjjeire-api verify` passed (Failsafe 518, 0 failures, 1 skipped). SPA lint, typecheck, unit and integration tests passed. Quickstart mongosh counts against the running Compose stack were not run: the API image is built outside this container. `OrganisationDataMoveIT` covers the counts. **2026-12-30:** counts on the running stack were only partly checked: 98 competitions and 349 products, none without `locationId`. Orders and sign-ups do not show the field in the API, and no count from before the move exists. Left open.

---

## Slice 5: Owners manage their own staff (US1, US4 owner half, P1)

**Goal**: the organisation issues its own staff tokens; every route follows the FR-001a role table and FR-001b personal-details rule; operators act only under an owner's 8-hour grant.
**Independent test**: the generated route × role × location matrix passes; a role change applies within one minute; the last owner cannot be removed.

### Phase 1: Specs & contracts

- [x] T066 [US1] Add `#9101`–`#9107`, `#9131`–`#9133` to `specs/features/platform.md`, `specs/stc/platform/spec.md` and `traceability.md`
- [x] T067 [P] [US1] New `specs/database-contracts/staff-login.md` (role `OWNER` | `MANAGER` | `COACH` | `FRONT_DESK`; `locationIds` "empty for `OWNER` (every location); at least one otherwise"; `email` lower-cased unique `ux_staff_email`; `securityVersion` "+1 on role, location or state change"; invariant "at least one `ACTIVE` `OWNER`"), plus `staff-credential.md`, `staff-link.md` (invite 7 days, sign-in 15 minutes, single use, TTL), `staff-session.md`, `staff-ceremony.md` (5 minutes), `support-grant.md` ("`endsAt` at most `startsAt` + 8 hours")
- [x] T068 [P] [US1] (no route was removed from the OpenAPI document, so no accepted break; staff and settings Pact interactions added 2026-12-30: `staff.pact.test.ts`, `organisation.pact.test.ts`) Add the workforce-token removal and new staff routes to `contracts/openapi-accepted-breaks.txt` where the gate flags them; Pact interactions for the staff session and admin routes
- [x] T069 [P] [US1] Seeder test dataset `seeder/data-test/staff-logins/`: one owner, one manager, one coach, one front desk, scoped to the two seeded locations
- [x] T070 [P] [US1] Update ADR-0014's local sign-in scope note: local sign-in becomes the staff issuer's development mode (ADR-0024)

### Phase 2: Tests first

- [x] T071 [P] [US1] T1: FR-001a as a table-driven unit test of the role → permission map (every cell, including refusals)
- [x] T072 [P] [US1] `#9102`, `#9103` JUnit IT: a generated matrix of every admin route family in `contracts/api-changes.md` × every role × own and other location; expected status from the table; refusals are 403 `urn:bjjeire:forbidden` with reason `role` or `location`
- [x] T073 [P] [US1] `#9107` JUnit IT: sign-up lists, order lists and CSV exports for coach and front desk carry no email, phone or date of birth; front desk sees an order's delivery name, delivery address and items; owner and manager see everything
- [x] T074 [P] [US1] `#9101` JUnit IT: an owner invites by email with role and locations; the invitee redeems the mailed link, registers a passkey (WebAuthn4J test authenticator), and signs in with it
- [x] T075 [P] [US1] `#9104` JUnit IT: removing or demoting the only active owner is 409 `urn:bjjeire:last-owner`, including two concurrent demotions of two owners
- [x] T076 [P] [US1] `#9105` JUnit IT with the fixed clock: after a role change or removal, the next request with the old token follows the new role within 60 seconds
- [x] T077 [P] [US1] `#9106` JUnit IT: a support grant lets the operator act; it ends at 8 hours and when the owner ends it; every request under it is in the audit log with the grant id; the owner can list it
- [x] T078 [P] [US1] JUnit IT: refresh rotation; reuse of a rotated refresh token revokes the session family; sign-in link request always 202
- [x] T079 [P] [US4] `#9131`, `#9133` JUnit IT: an athlete token signs in to the same account after the move and gets `ROLE_ACCOUNT` only; it is refused on every staff route
- [x] T080 [P] [US4] `#9132` JUnit IT: the move invites `bjjeire.bootstrap.owner-email` as owner once; a second start sends nothing
- [x] T081 [P] [US1] JUnit IT: a workforce (Entra) token is refused on every admin route
- [x] T082 [P] [US1] Vitest integration tests: staff sign-in pages, link redeem and passkey registration, staff management page, role-aware admin navigation (hidden tabs, "not allowed" page)
- [x] T083 [US1] `#9101`–`#9104`, `#9107`, `#9131`, `#9132` scenarios listed for `bjjeire-tests` (passkeys via Chromium's virtual authenticator)

### Phase 3: Implementation

- [x] T084 [US1] New `staff` package: entities and repositories per T067; one-time links through `Mailer`; WebAuthn ceremonies with challenges in `StaffCeremony` (verify Spring Security's WebAuthn API for stateless use first, research R9)
- [x] T085 [US1] Token service: `NimbusJwtEncoder` ES256, 15-minute tokens with `sub`, `role`, `loc`, `sv`, `grant`; signing key from settings (Key Vault in clusters, a local key under `local`); refresh cookie `HttpOnly`, `Secure`, `SameSite=Strict`, path `/api/v1/staff/session`
- [x] T086 [US1] `RoutingJwtDecoder` and `IssuerAwareAuthoritiesConverter`: add the staff issuer, map to `ROLE_STAFF` and `STAFF_<ROLE>`; remove the workforce decoder; `sv` check filter with a 30-second per-replica cache
- [x] T087 [US1] `SecurityConfig`: admin route families per FR-001a; services call `LocationGuard`; problem type `urn:bjjeire:forbidden` with reason
- [x] T088 [US1] `StaffView` mapper used by every admin DTO and CSV export carrying personal details (FR-001b)
- [x] T089 [US1] Support grants, their audit entries (`staffLoginId`, `supportGrantId` on `AuditLog`), and the owner's grant list
- [x] T090 [US4] Bootstrap the first owner from `bjjeire.bootstrap.owner-email` in the start-up move
- [x] T091 [US1] SPA: `lib/staff-auth.ts` replaces `lib/admin-auth.ts`; `features/staff` sign-in, link redeem, passkey registration, staff management and support grants; admin navigation by role
- [x] T092 [P] [US1] Remove MSAL workforce config from the SPA, `/config.json` (`staffIssuer` in) and gitops values; terraform's workforce app registration is left for its own cleanup (note it in the PR)

### Phase 4: Verify

- [x] T093 [US1] `mvn -pl src/bjjeire-api verify`; SPA lint, typecheck, test, integration, build; quickstart slice 5
- [x] T094 [US1] OpenAPI and Pact gates show only the recorded breaks (2026-12-30: CI's breaking gate passed on `main` at e02856f9 and published the contract, so this record's lines left `contracts/openapi-accepted-breaks.txt`; provider verification 33 of 33 locally)

**Checkpoint**: release as `feat!:` (workforce tokens no longer accepted).

---

## Slice 6: Money goes to the organisation's own payment account (US3, P1)

**Goal**: payments, refunds and figures follow the receiving account; one fee rule at 0%.
**Independent test**: with a connected test account, a sign-up and an order are paid to it with no application fee, and a refund comes from it.

### Phase 1: Specs & contracts

- [x] T095 [US3] Add `#9120`–`#9125`, `#9051` to `specs/features/platform.md`, `specs/stc/platform/spec.md` and `traceability.md`
- [x] T096 [P] [US3] `payment.stripeAccount` ("null = the platform's own account, before connection") and `payment.applicationFeeCents` in `bjjeire-competition-registration.md` and `merch-order.md`; `stripeAccountId` in `organisation-settings.md` and `location.md`
- [x] T097 [P] [US3] Slice 6 routes in `specs/stc/platform/contract.yaml` once served; `/internal/v1/stripe-events` noted as unused by callers until 008

### Phase 2: Tests first

- [x] T098 [P] [US3] T1: fee arithmetic from basis points (0 gives no `application_fee_amount`; rounding to whole cents)
- [x] T099 [P] [US3] `#9120` JUnit IT: onboarding returns a Stripe link per payee (central or per location); the account id is stored only once Stripe reports charges enabled; the fee shown is the configured basis points (0)
- [x] T100 [P] [US3] `#9121`, `#9051` JUnit IT with `RecordingPaymentGateway`: sign-up and order Checkout Sessions are created on the hosting or selling location's payee, with `orgSlug`, `locationId` and `bjjeireKind` metadata, no fee at 0%; stock and confirmation follow the re-read event
- [x] T101 [P] [US3] `#9122` JUnit IT: refunds are created on the payment's `stripeAccount`; a payment with none refunds on the platform account
- [x] T102 [P] [US3] `#9123` JUnit IT: in per-location mode a location with no connected account refuses sign-ups and checkout with a clear problem
- [x] T103 [P] [US3] `#9124` JUnit IT: summary and dashboard figures for owner (all), manager (own locations), coach (refused)
- [x] T104 [P] [US3] `#9125` JUnit IT: switching mode needs `confirm: true`; payments already taken keep their account
- [x] T105 [P] [US3] JUnit IT: the Connect webhook verifies the signature, fetches the event by id with the account header, and processes it once (duplicate and out-of-order events as ADR-0013); `/internal/v1/stripe-events` requires the platform service token
- [x] T106 [P] [US3] Vitest integration tests: payments settings page (mode, onboarding per payee, fee shown "0%")
- [x] T107 [US3] `#9120`, `#9121`, `#9051`, `#9124` scenarios listed for `bjjeire-tests`

### Phase 3: Implementation

- [x] T108 [US3] Confirm Stripe's current onboarding for new Standard accounts (Accounts v2 or OAuth, research R10) and record the choice in research.md
- [x] T109 [US3] `organisation` payments: onboarding, account links, mode switch; `bjj-platform.payments.fee-basis-points` default `0`
- [x] T110 [US3] Both gateways (`registration`, `order`): `RequestOptions.setStripeAccount`, `application_fee_amount` when above zero, metadata `orgSlug` and `locationId` via `common.StripeMetadata`; store `stripeAccount` and `applicationFeeCents`; refunds on the same account
- [x] T111 [US3] Connect webhook and the internal event route; processing reuses the existing `StripeEvent` and `OrderStripeEvent` stores
- [x] T112 [US3] Figures scoped by role and location in the order and competition summaries
- [x] T113 [US3] SPA payments page (built as its own owner tab, `/admin/payments`, beside Locations and Staff; there is no `/admin/settings` page)
- [x] T114 [P] [US3] `bjjeire-gitops` values: `BJJPLATFORM_PAYMENTS_FEEBASISPOINTS=0` in the base release. The Connect webhook secret has no cluster reference yet, as no Stripe secret does: it needs the Key Vault secret `bjj-api-stripe-connect-webhook-secret` in terraform first (owner). Local: compose and the deploy repo's local values

### Phase 4: Verify

- [ ] T115 [US3] `mvn -pl src/bjjeire-api verify`; SPA checks (both done 2026-12-12); quickstart slice 6 with the Stripe CLI and test keys (not run: needs the owner's Stripe test keys) **2026-12-30:** the slice 6 flow ran live through the site in Stripe test mode: a sign-up and an order each confirmed only after payment, and both were refunded. Not checked: the refund on the Stripe dashboard, and `perLocation` with a second connected account. Left open.

---

## Final: Polish & cross-cutting

- [x] T116 Run `spec-verifier` per slice (each `/build-feature` does) and `qa-subagent` for slices 1, 2, 4, 5 and 6 against the local stack **Done 2026-12-30:** QA of slices 1, 2, 4, 5 and 6 found seven bugs, all fixed with a failing test first: a currency without two decimals was charged 100 times its price (`#9110`), refused location fields were not named (`#9110`), only 100 locations were loaded (`#9110`), the fee label always said euro (`#9113`), a competition at another location showed a generic error (`#9102`), a support operator was offered the Features tab (`#9106`), and a finished competition scrolled sideways on a phone (`#9199`). The fixes have not been checked on the running stack, which needs new images.
- [x] T117 (done here, 2026-12-30: ids moved to `#9173`–`#9178`) Fix the umbrella `specs/005-bjj-gym-platform/spec.md` wording "operator = BJJ Éire staff" and move its Story 2 ids off `#9010`–`#9015` (or record that 008 does it)
- [x] T118 Set this record's status to "Implemented — living spec: `specs/features/platform.md`" once slice 6 ships (status set 2026-12-12); ADR-0021–0026 statuses note which parts applied in 007
- [ ] T119 Hand `/cover-spec platform` to the `bjjeire-tests` dev container

## Dependencies

- Slice 1 → every later slice (names).
- Slices 2 and 3 are independent of each other and of 4.
- Slice 4 → 5 (roles scope by location) → 6 (figures and refunds by role; payees by location).
- Within a slice: Phase 1 → Phase 2 (tests fail) → Phase 3 → Phase 4.

## Parallel examples

- Slice 1: T002, T003, T004 together; then T005, T006, T007 together.
- Slice 5: T071–T082 are separate test classes and can be written together; T084–T089 are sequential (one package, shared security config).
- Slice 6: T098–T106 together.

## Implementation strategy

MVP is slice 1 (smallest, unblocks every later diff). The platform is ready for a second organisation only after slice 6. Release after each slice; slices 1 and 5 are breaking (`feat!:`).
