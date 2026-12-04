# Research: Retire the Irish Directory

**Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md) · **Umbrella**: [../005-bjj-gym-platform/research.md](../005-bjj-gym-platform/research.md) (R16)

Every unknown came from reading the code. Nothing was left as NEEDS CLARIFICATION.

## R1. What depends on the directory outside its own packages

**Finding** (from `rg` over `src/`):

| Dependant | Uses | Action |
|---|---|---|
| `account/AccountServiceImpl` | `Gym`, `GymStatus`: checks that a chosen academy `gymId` is an active gym (`UNKNOWN_GYM`) | Remove the check. Academy becomes a typed name (R3) |
| `registration/RegistrationAdminServiceImpl` | `Gym`: the organiser's `targetGymId` when correcting an academy or merging teams (`UNKNOWN_GYM`, `GYM_NOT_ALLOWED`) | Remove `targetGymId`. A typed target name only |
| `config/MongoIndexInitializer` | Indexes, a TTL and stored-document migrations for `Gym`, `BjjEvent`, `Competition`, `Store` | Remove those indexes and migrations. Collections are **not** dropped here (R6) |
| `config/MongoConfig` | Directory entity registration and converters | Remove the directory entries |
| `config/SecurityConfig` | Public GET for `BJJ_EVENT`, `COMPETITION`, `GYM`, `STORE` | Replace with one rule that answers 410 on every method (R4) |
| `config/ReadOnlyModeFilter` | Protects directory writes | Stays. After this change it protects nothing and is reused for suspension in 007 (umbrella R13). Retired paths bypass it so they answer 410, not 503 |
| `deactivation/*` | `PeriodicDeactivationScheduler`, `MongoLeaderElection` and `DeactivationLock` drive only `BjjEventDeactivator` and `CompetitionDeactivator` | Delete the whole package. Sub-record 007 brings ShedLock for every sweep (umbrella R0 finding 4) |
| `seeder/SeederCollection`, `SeederJson` | The four directory collections | Remove them. `seeder/data/` holds only directory data and is emptied (R7) |
| `common/ApiRoutes` | `BJJ_EVENT`, `GYM`, `STORE`, `COMPETITION` | Keep the four constants, used only by the 410 rule, for one release |
| SPA `features/account/api/account-api.ts` | `getGyms` from `features/gyms` for the academy picker | Replaced by the academy suggestions call (R3) |
| SPA `components/layout/navigation/route-prefetch.ts`, `config/paths.ts`, `config/route-preload.ts`, `App.tsx` | Directory routes and preloads | Remove them, and add the closure route and redirects (R5) |

`audit`, `ApiCache`, `County`, `Location`, `GeoCoordinates` and `SocialMedia` are also used outside the directory. A shared type is removed only if the compiler and the architecture tests show it has no users left. That list is settled at build time, not guessed here.

## R2. Feature flags

- **Decision**: remove `BjjEvents`, `Gyms`, `Competitions`, `Stores`, `GymsMap` and `EventsMap` from `bjjeire.feature-flags`, the API's flag enum and the SPA's flag definitions and defaults.
  - Shop is shown when `Merch` is on (today: `Stores` or `Merch`).
  - Competitions is shown when `BjjEireCompetitions` is on (today: `Competitions` or `BjjEireCompetitions`).
  - `BjjEireCompetitions` and `Merch` are unchanged (FR-006).
- **Rationale**: a flag for something that no longer exists would let an environment value bring back a broken page.
- **Note**: the name `Competitions` is free again. Sub-record 007 reuses it for hosted competitions (umbrella R11). Removing it now avoids two meanings for one name.

## R3. Academy suggestions (Q1: A)

- **Decision**: a new public route, `GET /api/v1/bjjeire-competition/academies?q=<text>`, governed by `BjjEireCompetitions`.
  - It returns up to 10 distinct academy names that start with or contain `q` (2–40 characters; case, spacing and accents ignored).
  - The names are drawn **only from confirmed sign-ups**: academies already shown publicly on competitor lists, after the organiser's team merges.
  - Results are cached in `ApiCache` for 5 minutes.
- **Rationale**:
  - Using only names that are already public means the route reveals nothing new (FR-009). Names held only on private profiles never show up.
  - Organiser team merges (`MergeTeamsCommand`) already fold spelling variants, so suggestions converge on the merged names.
  - Competitors and the organiser use the same route.
- **Alternatives considered**:
  - Names from all saved accounts: would surface names only typed on a private profile.
  - A route behind sign-in only: organisers correct academies in admin, and the names are public anyway.
  - A hidden copy of the gym list: the owner rejected it (Q1).
- **Wire changes**:
  - The academy input loses `gymId` (account), and the organiser's academy correction loses `targetGymId`. Clients that still send them get 400, not silent acceptance.
  - Responses drop `academy.gymId`.
  - The problem codes `UNKNOWN_GYM` and `GYM_NOT_ALLOWED` are retired.
  - Stored `gymId` values stay in documents, as history only (`#9012`). Nothing reads them.
- **Team-points key migration (FR-008, SC-003)**:
  - Sign-ups carry `academyKey`. A directory-picked academy is keyed `gym:<gymId>`; a typed one is keyed `name:<trimmed, lower-cased, spaces collapsed>` (`bjjeire-competition-registration.md`, research R8 of 001). Without a migration, a new competitor typing "Gym X" would land in a different team from older competitors who picked "Gym X" from the directory.
  - **Decision**: a one-time stored-document migration in `MongoIndexInitializer`, in the existing pattern used for open-ended dates and versions. It rewrites every `academyKey` and `affiliationKey` starting `gym:` to `name:<normalised stored academy name>`, on registrations and on account competitor details. It's idempotent, because a rewritten key no longer starts with `gym:`.
  - The normaliser is extended to ignore accents as well, matching the suggestions route. It's T1-tested, and a T2 IT seeds `gym:` keys and asserts that the team-points grouping is unchanged.
  - Edge: two different directory gyms with the same name would merge into one team. That's accepted, since the organiser can split them with today's team tools, and none exist in the test data.

## R4. "Gone" for retired API routes

- **Decision**: one controller in `web`, `RetiredDirectoryController`, maps `/api/v1/gym`, `/bjjevent`, `/store` and `/competition`, and everything under them, for **every** method. Each answers `410 Gone` with a `ProblemDetail` of type `urn:bjjeire:directory-closed` and a link to the closure page.
  - `SecurityConfig` permits those paths with no token, so a write gets 410 and not 401.
  - `ReadOnlyModeFilter` skips them.
  - The rate limit still applies.
  - The OpenAPI document hides the controller, so the published contract no longer lists the routes (FR-005).
- **Removal**: the next release deletes the controller and the four route constants. That must happen **before** sub-record 007 reuses `/api/v1/competition` for hosted competitions. It's recorded as a gate in the umbrella's `tasks.md`.
- **Contract gate**: `check_openapi_breaking` and `check_frontend_api_compat` are expected to fail. The PR records the break as intended (ADR-0002), and the commit is `feat!:`. The Pact file loses the directory interactions in the same PR.

## R5. SPA routes, the closure page and indexing

- **Decision**:
  - A new page, `DirectoryClosedPage`, at `/directory-closed`. Its copy lives in `config/content/` through `ui-content.ts`, its test ids in a new `constants/directoryClosedDataTestIds.ts`, and it works in all three themes.
  - `legacyRedirects` becomes:
    - `/gyms/*`, `/events/*` and `/stores/*` → `/directory-closed`. This replaces today's `/stores/*` → `/shop` redirect, because the store directory no longer exists on Shop.
  - Shop removes the directory section and its search. Unknown query parameters on `/shop` are dropped with `replace` (`#9009`).
  - Competitions removes the directory list and its search. The featured BJJ Éire section becomes the whole page, with its existing empty state.
  - The home path: the first enabled of Competitions (`BjjEireCompetitions`), Shop (`Merch`), else About (FR-004).
  - `public/sitemap.xml` lists only `/`, `/competitions` (when live), `/shop` (when live) and `/about`. `sitemap.unit.test.ts` is updated.
  - **Noindex**: the `Caddyfile` sends `X-Robots-Tag: noindex` for `/directory-closed`, `/gyms*`, `/events*` and `/stores*`. The page also sets `<meta name="robots" content="noindex">`. A header is used because crawlers may not run JavaScript.
- **Alternatives considered**:
  - A 404 page: loses the explanation.
  - Redirecting old links to Competitions: confusing, because the visitor asked for a gym.
  - A server-side 410 for SPA paths: Caddy can't tell retired SPA paths from live ones without a list, and the header covers indexing.

## R6. Archiving the data

- **Decision**: an operator run-book in `docs/directory-archive.md`.
  1. Before the release reaches an environment, run `mongodump` on the four collections (`Gym`, `BjjEvent`, `Competition`, `Store`). Store the output as a gzip archive in the existing images storage account, container `directory-archive/<env>/<date>/`, with access limited to the organiser and operators.
  2. Record the document counts. A `mongorestore --dryRun` against a scratch database proves the archive is readable (SC-004).
  3. Collections stay in place in this release.
  4. A follow-up release, once a week of logs shows no reads, drops the collections with a one-off script run by the operator. The script isn't part of the API.
- **Rationale**:
  - FR-010 calls for an archive before removal, and for removal only once nothing reads the data.
  - The API no longer touches the collections, so leaving them costs only disk.
- **Alternatives considered**:
  - Dropping the collections on startup: irreversible and untestable.
  - Keeping the data in the live database indefinitely: it's unused data covered by GDPR (the gym contact details).

## R7. Seeder

- **Decision**:
  - Delete `seeder/data/{gyms,bjj-events,competitions,stores}` and `seeder/data-test/{gyms,bjj-events,competitions,stores}`, and remove their collections from `SeederCollection`.
  - `seeder/data/` becomes empty. The seeder Job then runs and loads nothing, so no gitops change is needed to keep it healthy.
  - `seeder/data-test/` keeps accounts, BJJ Éire competitions, registrations, products, orders and photos (FR-012).
  - Removing the seeder Job from prod is a gitops follow-up.

## R8. Documentation (FR-013)

- **Decision**: in the same PR:
  - `README.md` (summary line 7, the end-user flow sequence, the `.env` example scope);
  - `docs/architecture.md` (summary, runtime and end-user flow, the API package table, the frontend feature list);
  - `specs/system-architecture.md` (summary, the API shape table);
  - `AGENTS.md` (Project Overview: "Full-stack BJJ directory for Ireland").

  Each says "BJJ Éire competitions and merch", with one line that the Irish directory was retired (spec 006). The README and architecture sequence diagrams are edited together, as `docs/architecture.md` asks.
- **Constitution 1.4.1**: principle II drops `event`, `gym`, `competition`, `store` and `deactivation` from its package lists. Principle V drops "List/get endpoints of the directory are public" and the directory catch-all wording, and keeps the admin catch-all for remaining admin writes. Add an amendment note and its migration line. It's a patch because no principle changes.
- **Living specs**: `specs/features/gyms.md` and `events.md` get status "Withdrawn by 006", keeping their ids. `competitions.md` Part 1 and `shop.md` Part 1 are marked withdrawn. `#5008` is amended to point at `#9013`. Database contracts `gym.md`, `bjj-event.md`, `competition.md` and `store.md` are marked withdrawn. `specs/stc/{gyms,events}/` traceability rows are marked withdrawn, and the competitions and shop overlays lose their directory rows.

## R9. Testing

- **Approach**: each new behaviour gets a failing test first; removed behaviour has its tests deleted in the same commit as its code.
  - **T2 (`*IT`)**: `RetiredDirectoryIT` checks every retired route and method (GET, POST, PUT, PATCH, DELETE, with and without a token) answers 410 with the problem type (`#9004`). `FeatureFlagIT` checks the removed switches aren't listed (`#9011`). `AcademySuggestionsIT` covers suggestions drawn only from confirmed sign-ups, the 10-result cap, normalisation, and the flag off giving the feature-gate answer (`#9013`). `RegistrationAdminIT` checks `targetGymId` gives 400 and a typed target is accepted (`#9014`). `AccountIT` checks `gymId` gives 400, and an existing stored academy with a `gymId` still reads back with its name (`#9012`).
  - **T1**: the academy-name normaliser (case, spacing, accents).
  - **T3/T4 (Vitest)**: navigation without Gyms or Events (`#9001`); legacy redirects (`#9002`); `/shop?search=` cleaned (`#9009`); the home path chooser (`#9008`); the closure page in three themes (`#9010`); the academy picker with suggestions and free text (`#9013`); the sitemap (`#9005`).
  - **T6 (`bjjeire-tests`)**: the ids listed in the spec's Acceptance Coverage. Gyms, events and directory specs are withdrawn there in a coordinated PR.
  - **Contracts**: the OpenAPI break is intended, and Pact drops the directory interactions. The academy suggestions interaction is added.
