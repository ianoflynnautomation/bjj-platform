---
description: "Task list for retiring the Irish directory"
---

# Tasks: Retire the Irish Directory

**Input**: Design documents from `specs/006-retire-irish-directory/`: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/api-changes.md](contracts/api-changes.md), [contracts/spa-routes.md](contracts/spa-routes.md), [quickstart.md](quickstart.md)

**Prerequisites**: spec.md, plan.md

Build with `/build-feature specs/006-retire-irish-directory/spec.md`. Do not run `/speckit-implement`. One pull request for Phases 1–9 (an intended breaking change, `feat!:`). Phase 10 is the next release.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story id (US1 … US5, from spec.md)
- Name the feature package or folder. Give an exact file path only when the path is itself a contract, and derive the rest from the code while building

## Path Conventions

- API: `src/bjjeire-api/src/main/java/com/bjjeire/api/<feature>/` (`bjjeirecompetition`, `registration`, `account`, `config`, `web`, `seeder`; deleted: `gym`, `event`, `store`, `competition`, `deactivation`)
- SPA: `src/bjjeire-app/src/features/<feature>/` (`account`, `bjjeire-competitions`, `merch`, `feature-flags`; deleted: `gyms`, `bjjevents`, `stores`, directory parts of `competitions`)
- Seeder: `seeder/data/`, `seeder/data-test/`
- Other repos, edited from this container but never applied or pushed from it: `/workspaces/bjjeire-tests`, `/workspaces/bjjeire-gitops`, `/workspaces/bjjeire-deploy`

## Story order

The spec's priorities are US1, US2 and US4 at P1, and US3 and US5 at P2. The **build** order differs, because of dependencies (plan § Delivery order):

1. **US4** (academy) goes first, while gyms still exist, so the picker and team points never break.
2. **US3** (API retirement) next.
3. **US1** and **US2** (SPA) after the API, since they need regenerated types.
4. **US5** (archive) is a run-book and can be written any time before release.

---

## Phase 1: Specs, contracts and governance

**Purpose**: record the intended break and the new requirement range before any code moves.

- [x] T001 Amend `.specify/memory/constitution.md` to **1.4.1**:
  - principle II drops `event`, `gym`, `competition`, `store` and `deactivation` from its package lists;
  - principle V drops "List/get endpoints of the directory are public", keeps the admin catch-all for remaining admin writes, and drops the read-only-mode clause that names the directory;
  - add a dated amendment note: "Patch: the Irish directory retired (spec 006); no principle changes. Migration: in-flight specs no longer reference gym, event, store or the competition directory."
- [x] T002 [P] Add the deliberate breaks to `contracts/openapi-accepted-breaks.txt` in the file's existing format, each with "nothing is live; spec 006":
  - the removal of `/api/v1/gym*`, `/api/v1/bjjevent*`, `/api/v1/store*` and `/api/v1/competition*`;
  - the removal of `academy.gymId` (request and response) and `targetGymId`;
  - the feature-flag keys `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap` and `EventsMap`.
- [x] T003 [P] Take the `#9xxx` range. In `specs/stc/README.md`, add the platform epic (`#9001`–`#9016` for 006, provisional; the range continues for 005's sub-records). Create `specs/stc/platform/spec.md` with a **Requirements** line and one section per issue `#9001`–`#9016`, each with its **Owns** tier from spec § Acceptance Coverage. Create `specs/stc/platform/traceability.md` (empty table) and `specs/stc/platform/contract.yaml` (served surface: empty until this ships).
- [x] T004 [P] Create `specs/features/platform.md` (living spec): the closure page, navigation and home routing (`#9001`, `#9002`, `#9005`, `#9008`–`#9010`), with **Status**, **API**, **SPA routes** and **Feature flags** lines in the style of `specs/features/shop.md`.
- [x] T005 [P] Withdraw the retired living specs, keeping every id with a note "Withdrawn by spec 006 (2026-12-03)":
  - `specs/features/gyms.md` and `events.md`: set **Status** to withdrawn;
  - `specs/features/competitions.md`: Part 1 (`#3001`–`#3005`) withdrawn; amend `#5008` to "superseded by `#9013`" and rewrite the **Academy** paragraph for typed names with suggestions;
  - `specs/features/shop.md`: Part 1 and User Story 4 (`#4001`–`#4007`) withdrawn; update the header lines (API, flags, routes).
- [x] T006 [P] Mark `specs/database-contracts/gym.md`, `bjj-event.md`, `competition.md` and `store.md` as **Withdrawn (spec 006)**, with the archive pointer.
- [x] T007 [P] In `specs/database-contracts/account.md` and `bjjeire-competition-registration.md`, update the academy rows exactly as `data-model.md` states:
  - `academy.gymId`: "**Write: not accepted** (400 if sent). Stored values kept as history. Not returned";
  - `academyKey` and `affiliationKey`: "Always `name:<normalised>`", with the normalisation rule "trim; collapse whitespace; lower-case; strip accents".
- [x] T008 [P] In `specs/stc/gyms/`, `specs/stc/events/`, `specs/stc/competitions/` and `specs/stc/shop/`, mark the retired rows withdrawn in `spec.md` and `traceability.md`. Remove the directory routes from each `contract.yaml`.
- [x] T009 [P] In `/workspaces/bjjeire-tests/specs/features/`:
  - withdraw `gyms.md` and `events.md`, and the directory sections of `competitions.md` and `shop.md`, keeping the ids;
  - create `platform.md` with planned scenarios for `#9001`–`#9003`, `#9005`–`#9010`, `#9012` and `#9013`, in that file's wording.

  Scenarios only. That repo writes the tests (`/cover-feature`).

**Checkpoint**: the specs, overlays and accepted breaks agree. No code has changed.

---

## Phase 2: Tests first

**Purpose**: failing tests for every new behaviour, each tagged with its issue (`@Tag("#NNNN")` in JUnit, the issue in the Vitest `it` title). Run them and confirm they fail for the right reason before Phase 3. Tests for removed behaviour are deleted with their code, not here.

### API (T1, T2)

- [x] T010 [P] [US4] T1 test for the academy-name normaliser in `bjjeirecompetition`: "trim; collapse whitespace; lower-case; strip accents". "Gym X", "gym  x" and "Gým X" give `gym x`. `null` and blank give no key.
- [x] T011 [P] [US4] T2 `AcademySuggestionsIT` (`#9013`), for `GET /api/v1/bjjeire-competition/academies`:
  - `q` 2–40 characters after trimming, otherwise 400 `urn:bjjeire:validation`;
  - at most 10 results, ordered by confirmed sign-up count (descending), then name;
  - names only from **confirmed** sign-ups: unpaid sign-ups and names only on account profiles are never returned;
  - one entry per normalised key, showing the most frequent spelling;
  - with `BjjEireCompetitions` off, the existing feature-gate answer.
- [x] T012 [P] [US4] T2 in the account ITs (`#9012`, `#9013`):
  - `PUT /api/v1/account/me` with `academy.gymId` gives 400, code `ACADEMY_GYM_RETIRED`;
  - `{ "name": "Gym X" }` and `null` are accepted;
  - a stored academy with a `gymId` reads back with the same `name` and no `gymId` in the response.
- [x] T013 [P] [US4] T2 in the registration admin ITs (`#9014`): the organiser's academy correction and `MergeTeamsCommand` with `targetGymId` give 400 `ACADEMY_GYM_RETIRED`, and a typed target name is accepted.
- [x] T014 [P] [US4] T2 `AcademyKeyMigrationIT` (`#9012`, SC-003):
  - seed registrations and accounts with `academyKey` and `affiliationKey` of the form `gym:<id>`;
  - run the stored-document migration: every key becomes `name:<normalised stored name>`, a second run changes nothing, and the team-points results for a seeded finished competition are identical before and after.
- [x] T015 [P] [US3] T2 `RetiredDirectoryIT` (`#9004`): `/api/v1/gym`, `/bjjevent`, `/store` and `/competition`, and a sub-path of each, for GET, POST, PUT, PATCH and DELETE, with no token, with an admin token and with read-only mode on, all give `410`, `application/problem+json`, `type` `urn:bjjeire:directory-closed`. The served OpenAPI document lists none of these paths.
- [x] T016 [P] [US3] T2 in the feature-flag IT (`#9011`): `GET /api/v1/featureflag` has no `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap` or `EventsMap`, and `BjjEireCompetitions` and `Merch` behave as before.

### SPA (T3, T4)

- [x] T017 [P] [US4] Vitest for the academy picker in `features/account` (`#9013`): typing 2+ characters shows suggestions from the new route (mocked); picking one or keeping free text both save `{ name }`; "no academy" saves `null`; no gym list is fetched.
- [x] T018 [P] [US1] Vitest for navigation (`#9001`): no Gyms or Events entry. Competitions shows when `BjjEireCompetitions` is on and Shop when `Merch` is on, each hidden when off.
- [x] T019 [P] [US1] Vitest for the home path (`#9008`): the first of `/competitions` (`BjjEireCompetitions`), `/shop` (`Merch`), else `/about`. Unknown paths follow the same rule.
- [x] T020 [P] [US1] Vitest integration for `CompetitionsPage` (`#9006`) and `ShopPage` (`#9007`): no directory list or directory search, and the existing empty states when there's nothing to show.
- [x] T021 [P] [US2] Vitest for legacy redirects (`#9002`, `#9009`): `/gyms`, `/gyms/x`, `/events/y`, `/stores` and `/stores/z` land on `/directory-closed`; `/shop?search=x` lands on `/shop` without `search`.
- [x] T022 [P] [US2] Vitest for `DirectoryClosedPage` (`#9010`): heading, links to Competitions and Shop (each only when on) and About, `<meta name="robots" content="noindex">`; renders in the light, dark and competition themes; test ids from `constants/directoryClosedDataTestIds.ts` (`page`, `heading`, `competitionsLink`, `shopLink`, `aboutLink`).
- [x] T023 [P] [US2] Update `src/bjjeire-app/src/__tests__/sitemap.unit.test.ts` (`#9005`): `public/sitemap.xml` lists exactly `/`, `/competitions`, `/shop` and `/about`.
- [x] T024 [P] [US4] Pact consumer test in `src/bjjeire-app/src/contracts/pact/` for `GET /api/v1/bjjeire-competition/academies?q=gy` → 200 `[{ "name": … }]`.

**Checkpoint**: every test above fails, and none fails for an unrelated reason.

---

## Phase 3: US4, competitors keep their academy (P1, built first)

**Goal**: academy is a typed name with suggestions, and team points are unchanged, before any gym code goes.

**Independent test**: T010–T014 and T017 pass while the directory still exists.

- [x] T025 [US4] Add the shared normaliser in `bjjeirecompetition` ("trim; collapse whitespace; lower-case; strip accents"). Use it for `academyKey` and `affiliationKey` wherever they're computed today (`registration`, `account`), replacing the current lower-case-and-collapse logic.
- [x] T026 [US4] Add the suggestions query and service in `bjjeirecompetition`: distinct `academy.name` from confirmed `BjjEireCompetitionRegistration`s, grouped by normalised key, most frequent spelling, "at most 10", through `ApiCache` (5 minutes). Expose it as `GET /api/v1/bjjeire-competition/academies?q=` ("`q` … 2–40 characters after trimming"). Make it public in `config/SecurityConfig` under the existing `BjjEireCompetitions` gate.
- [x] T027 [US4] In `account`: remove `gymId` from the academy input and response DTOs. Reject a request carrying it with 400 `ACADEMY_GYM_RETIRED`. Remove the active-gym check (`UNKNOWN_GYM`). The academy name is "string ≤ 80, typed (trimmed), or `null`".
- [x] T028 [US4] In `registration`: remove `targetGymId` from the organiser's correction and from `MergeTeamsCommand` (400 `ACADEMY_GYM_RETIRED` if sent), and remove the `UNKNOWN_GYM` and `GYM_NOT_ALLOWED` branches. Problem codes are listed in `web/ProblemTypes` or wherever they're declared.
- [x] T029 [US4] In `config/MongoIndexInitializer`, add the idempotent stored-document migration: every `academyKey` and `affiliationKey` starting `gym:` on registrations and accounts is rewritten to `name:<normalised stored name>`. Log the counts, as the existing migrations do.
- [x] T030 [US4] In `features/account`, rewrite `academy-picker.tsx`: a text input with suggestions from the new route (debounced, from 2 characters), free text allowed, and a "No academy" option. Remove the `getGyms` import from `account-api.ts`. Copy goes in `config/content/`.
- [~] T031 [US4] (partial: the team-merge form already sends a typed name only; suggestions were not added there, to keep its test ids stable for bjjeire-tests) Update `features/account-admin` and `features/bjjeire-competition-admin` (`team-merge-form.tsx`, admin sign-ups, academy correction) to send typed names only, with suggestions from the same route.

**Checkpoint**: T010–T014, T017 and T024 pass. The existing registration, account and results ITs are still green.

---

## Phase 4: US3, programs that called the directory are told it's gone (P2)

**Goal**: the API no longer contains the directory. Its old routes answer 410 for one release.

**Independent test**: T015 and T016 pass, and `mvn -pl src/bjjeire-api verify` is green apart from the intended OpenAPI break.

- [x] T032 [US3] Add `web/RetiredDirectoryController`, hidden from OpenAPI, mapping `ApiRoutes.GYM`, `BJJ_EVENT`, `STORE` and `COMPETITION` and everything under them, for all methods → 410 `ProblemDetail` `urn:bjjeire:directory-closed`. The title is "The BJJ Éire directory has closed", the detail per `contracts/api-changes.md`, and `instance` is the path. Add a code comment: "Delete in the next release (tasks.md T055)".
- [x] T033 [US3] In `config/SecurityConfig`, replace the four public directory GET matchers with one `permitAll` for those paths on all methods. In `config/ReadOnlyModeFilter`, skip those paths. Keep the rate limit.
- [x] T034 [US3] Delete the packages `gym`, `event`, `store`, `competition` and `deactivation`, and their tests under `src/test/java/com/bjjeire/api/`. Fix every compile error by removing the directory branch, not by stubbing it.
- [x] T035 [US3] In `config/MongoIndexInitializer` and `config/MongoConfig`, remove the directory indexes, the TTL index definition, the open-ended-date and version migrations for `Gym`, `BjjEvent` and `Competition`, and the directory entity registration. Don't drop collections (research R6).
- [x] T036 [US3] Remove the feature flags `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap` and `EventsMap` from `src/main/resources/application.yml` (`bjjeire.feature-flags`), the flag enum and service in `web`, and any `FEATURE_*` reference in `docker-compose*.yml` and `.env.example`.
- [x] T037 [US3] In `seeder`, remove the directory collections from `SeederCollection` and `SeederJson`. Delete `seeder/data/{gyms,bjj-events,competitions,stores}/` and `seeder/data-test/{gyms,bjj-events,competitions,stores}/`. Check that the seeder runs against an empty `seeder/data/` and loads the remaining test data unchanged (FR-012).
- [x] T038 [US3] Delete the shared types in `common` that the compiler and the architecture tests show have no users left. Delete nothing that still compiles in use.

**Checkpoint**: T015 and T016 pass. Every remaining API test is green.

---

## Phase 5: US1, the site no longer shows the directory (P1)

**Goal**: navigation, Competitions, Shop and the home path show only BJJ Éire competitions and merch.

**Independent test**: T018–T020 pass, and in the browser the navigation is Competitions, Shop and About.

- [x] T039 [US1] Regenerate the API types: `npm run gen:api-types`, then reorder to the running API's order and run Prettier, per the regenerating-types note. Never hand-edit `types/api.ts`.
- [x] T040 [US1] Before deleting, move anything that `features/bjjeire-competitions`, `features/registrations` or `pages/CompetitionsPage.tsx` imports from `features/competitions` into `features/bjjeire-competitions`. Then delete `features/gyms`, `features/bjjevents`, `features/stores` and the directory parts of `features/competitions`, with their tests, and `pages/GymsPage.tsx` and `pages/EventsPage.tsx`, with their tests (including the map browser tests).
- [x] T041 [US1] Update `pages/CompetitionsPage.tsx` to BJJ Éire competitions only, and `pages/ShopPage.tsx` to merch only, each with its existing empty state.
- [x] T042 [US1] Remove the directory flags from `features/feature-flags` (definitions and defaults). Show Shop on `Merch` alone and Competitions on `BjjEireCompetitions` alone.
- [x] T043 [US1] Update `config/paths.ts`, `config/route-preload.ts`, `config/api-routes.ts`, `config/features.ts`, `App.tsx` (home path: Competitions, Shop, About) and `components/layout/navigation/*` (`nav-items.ts`, `route-prefetch.ts` and their tests). Remove the gym, event and store copy from `config/content/` and their `constants/*DataTestIds.ts` files.
- [x] T044 [US1] Remove the directory interactions from the Pact consumer tests in `contracts/pact/`, and regenerate the Pact file.

**Checkpoint**: T018–T020 pass. `npm run lint && npm run typecheck && npm test` is green.

---

## Phase 6: US2, old links and search results land somewhere useful (P1)

**Goal**: a closure page, legacy redirects, `noindex`, and a site map of live pages only.

**Independent test**: T021–T023 pass, and `curl -sI localhost:3000/directory-closed` shows `X-Robots-Tag: noindex`.

- [x] T045 [US2] Add `pages/DirectoryClosedPage.tsx` (`export const DirectoryClosedPage = function DirectoryClosedPage()`):
  - copy from a new `directoryClosed` block in `config/content/`, exported through `ui-content.ts`;
  - test ids from the new `constants/directoryClosedDataTestIds.ts`;
  - semantic theme tokens only, and `PageLayout` stays transparent;
  - links to Competitions and Shop shown only when their switches are on;
  - `<meta name="robots" content="noindex">`.

  Add the `/directory-closed` path in `config/paths.ts`.
- [x] T046 [US2] Replace `legacyRedirects` in `config/paths.ts`: `/gyms/*`, `/events/*` and `/stores/*` → `/directory-closed`. Remove the old `/stores/*` → `/shop` entry. On `/shop`, drop query parameters other than merch's own, with `replace`.
- [x] T047 [US2] Update `public/sitemap.xml` to `/`, `/competitions`, `/shop` and `/about`. In `Caddyfile`, add `X-Robots-Tag: noindex` for `/directory-closed`, `/gyms*`, `/events*` and `/stores*`.

**Checkpoint**: T021–T023 pass.

---

## Phase 7: US5, the directory's data is kept, not lost (P2)

**Goal**: an operator can archive, verify and later drop the directory data.

**Independent test**: following the run-book on dev gives an archive whose counts match, and a restore dry-run succeeds (SC-004).

- [x] T048 [US5] Write `docs/directory-archive.md`:
  1. Before the release reaches an environment, run `mongodump` of `Gym`, `BjjEvent`, `Competition` and `Store` as gzip to the images storage account, container `directory-archive/<env>/<date>/`, readable by the organiser and operators only.
  2. Record the document counts in the run-book table.
  3. Run `mongorestore --dryRun` to a scratch database.
  4. Follow-up drop: one week of logs with no reads, then the operator script.
- [x] T049 [US5] Add the operator drop script as `tools/directory-archive/drop-directory-collections.sh`, next to the existing `tools/images`. It's not part of the API, and there's no top-level `scripts/` folder in this repo. It refuses to run unless an archive record exists for that environment and date, and prints the counts before dropping.

---

## Phase 8: Docs and polish (FR-013, SC-007)

- [x] T050 [P] Update `README.md`:
  - summary line 7: BJJ Éire competitions and merch, plus one line "The Irish directory of gyms, events and stores was retired (spec 006).";
  - the end-user flow sequence: Competitions and Shop, `/api/v1/bjjeire-competition`, `/api/v1/product`;
  - the `.env` example scope.

  Edit the matching sequence in `docs/architecture.md` together with it.
- [x] T051 [P] Update `docs/architecture.md` (summary, runtime, end-user flow, the API package table, the frontend feature list, the `deactivation` row) and `specs/system-architecture.md` (summary, the API shape table, collections). Each mentions the directory only in the single retirement line.
- [x] T052 [P] Update `AGENTS.md` Project Overview ("Full-stack BJJ directory for Ireland") to "BJJ Éire competitions and merch", plus the retirement line.
- [x] T053 [P] Update the follow-up repos (edit only; never apply or push from here):
  - `/workspaces/bjjeire-gitops`: remove `BJJ_EVENTS`, `GYMS`, `STORES`, `COMPETITIONS`, `FEATURE_GYMS` and `FEATURE_STORES` from `kubernetes/apps/base/bjj-eire/app/helmrelease.yaml` and `apps/base/bjj-eire-preview/controller/values-ephemeral.yaml`;
  - `/workspaces/bjjeire-deploy`: remove the same keys from `bjj-eire*/artifact/values*.yaml`.

  Note in each that they must ship with or after this API release.

---

## Phase 9: Verify

- [x] T054 Run the checks:
  - `mvn -pl src/bjjeire-api test`, targeted at T010–T016, then the registration, account, product and order ITs (SC-005), then `mvn clean verify`;
  - `cd src/bjjeire-app && npm run lint && npm run typecheck && npm test && npm run build`;
  - confirm `check_openapi_breaking` and `check_frontend_api_compat` report only the breaks in T002, and that the Pact file has no directory interactions;
  - work through [quickstart.md](quickstart.md) §1–§3;
  - fill `specs/stc/platform/traceability.md` with each issue's real test and implementation paths;
  - run `/review`, then `spec-verifier` against `spec.md` with the diff.

---

## Phase 10: Next release (tracked, not in this PR)

- [ ] T055 Delete `web/RetiredDirectoryController`, its `SecurityConfig` and `ReadOnlyModeFilter` entries, the constants `ApiRoutes.GYM`, `BJJ_EVENT`, `STORE` and `COMPETITION`, and `RetiredDirectoryIT`. **Must merge before sub-record 007 uses `/api/v1/competition`.**
- [ ] T056 After a week of logs with no reads of the four collections in each environment, the operator runs the drop script (T049) per `docs/directory-archive.md`.

---

## Dependencies

```text
Phase 1 (specs) ─► Phase 2 (failing tests) ─► Phase 3 US4 ─► Phase 4 US3 ─► Phase 5 US1 ─► Phase 6 US2 ─► Phase 8 ─► Phase 9
                                                    Phase 7 US5 (any time after Phase 1; before release)
Phase 9 ─► release ─► Phase 10 (T055 before 007; T056 after a week with no reads)
```

- US4 before US3: the academy code stops depending on `gym` before `gym` is deleted.
- US3 before US1: the SPA types are regenerated from the API without directory routes (T039).
- US2 depends on US1's route and paths changes (T043).
- `bjjeire-tests` (T009) merges in a coordinated PR alongside this one.

## Parallel opportunities

- Phase 1: T002–T009 all [P] after T001.
- Phase 2: T010–T024 all [P] (separate test files).
- Phase 3: T025 first. Then T026–T029 (API) alongside T030–T031 (SPA).
- Phase 8: T050–T053 all [P].
- Example: one agent writes T011–T016 (API ITs) while another writes T017–T023 (Vitest).

## Implementation strategy

- **MVP** is US4 + US3 + US1 (Phases 3–5). After them the site shows no directory, the API answers 410, and academies and team points are safe.
- US2 (Phase 6) finishes the visitor experience for old links.
- US5 (Phase 7) is needed before the release reaches an environment that holds real directory data.
- All of it ships as one `feat!:` PR, because it's one intended contract break. The release reaches production with BJJ Éire competitions and/or merch switched on (spec Q2).
