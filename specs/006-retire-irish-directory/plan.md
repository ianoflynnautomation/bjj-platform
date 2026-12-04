# Implementation Plan: Retire the Irish Directory

**Branch**: `006-retire-irish-directory` | **Date**: 2026-12-03 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/006-retire-irish-directory/spec.md` (sub-record 006 of [005](../005-bjj-gym-platform/plan.md))

## Summary

The change removes the Gyms, Events, competition directory and store directory features from the API, the SPA, the seed data and the docs. It replaces them with:

- a closure page;
- legacy redirects, with `noindex`;
- a "410 Gone" answer for one release on the old API routes.

Competitors' academies change from a directory pick to a typed name, with suggestions drawn only from academy names already public on confirmed sign-ups.

The directory data is archived by an operator run-book before release. It's dropped in a later release.

BJJ Éire competitions, merch, accounts and admin are untouched apart from the academy input. The OpenAPI break is intended (`feat!:`). Design detail is in [research.md](research.md).

## Technical Context

**Language/Version**: Java 25 (API) · TypeScript 5.x / React 19 (SPA)

**Primary Dependencies**: Spring Boot 4, Spring Data MongoDB, Vite 7, MSAL. No new dependencies.

**Storage**: MongoDB. Four collections become unused and are archived (R6). No new collection. The academy name normalisation reads `BjjEireCompetitionRegistration`.

**Testing**: JUnit + Testcontainers (`*IT`) · Vitest · Pact · Playwright in `bjjeire-tests`

**Target Platform**: AKS (Flux) · local docker-compose

**Project Type**: modular monolith (API + SPA). Acceptance tests are in `bjjeire-tests`.

**Performance Goals**: academy suggestions answer like other cached public reads, within the normal page budget.

**Constraints**:
- An OpenAPI/Pact break, intended.
- Path-filtered CI.
- Three themes.
- Copy in `config/content/`, test ids in `constants/*DataTestIds.ts`.
- `/api/v1/competition` must be free (its 410 removed) before 007 reuses it.

**Scale/Scope**:
- 4 API feature packages and the `deactivation` package removed (about 60 classes).
- 4 SPA feature folders and 3 pages removed.
- 1 new route, 1 new page.
- About 13 requirement issues added, and about 45 withdrawn.

## Constitution Check

_GATE: must pass before research. Re-checked after design._

| Gate | Result | Notes |
|---|---|---|
| Package-by-feature (ADR-0001) | **Pass** | Removes whole feature packages. The academy suggestions route lives in `bjjeirecompetition` (it reads sign-ups). The 410 controller goes in `web`, alongside the other cross-cutting controllers |
| Wire-shape change has OpenAPI/Pact/spec updates (ADR-0002) | **Pass, intended break** | The same PR updates the living specs, database contracts, SPA types (`gen:api-types` per the regenerating-types note), the Pact file, and `bjjeire-tests` Zod schemas (coordinated PR). Commit `feat!:` |
| No CI job left out of the aggregator (ADR-0003) | **Pass** | No new jobs. Path filters for removed folders need no change |
| Three themes, no ad-hoc strings (ADR-0011, ADR-0008) | **Pass** | The closure page uses semantic tokens. Copy and test ids are centralised |
| No new cloud stack | **Pass** | The archive uses the existing storage account |
| Principle V: public reads, authenticated writes | **Pass** | The suggestions route is a public read of already-public data. Retired routes answer 410 to everyone, with no write path left |
| Constitution text matches the code | **Patch 1.4.1** | Principle II and V lists drop the retired packages and directory wording (FR-013). No principle changes |

**Gate result**: **pass**.

**Post-design re-check**: [contracts/](contracts/) add one public GET and remove two input fields. [data-model.md](data-model.md) adds no collections. Still **pass**.

## Project Structure

### Documentation (this feature)

```text
specs/006-retire-irish-directory/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── api-changes.md
│   └── spa-routes.md
├── checklists/requirements.md
└── tasks.md            # /speckit-tasks
```

Living docs changed in the same PR:

```text
specs/features/{gyms,events}.md                  → status: Withdrawn by 006
specs/features/{competitions,shop}.md            → Part 1 withdrawn; #5008 → #9013
specs/features/platform.md                        (new: closure page, navigation, home routing)
specs/database-contracts/{gym,bjj-event,competition,store}.md → Withdrawn
specs/database-contracts/{account,bjjeire-competition-registration}.md → academy.gymId historical
specs/stc/{gyms,events}/                          → withdrawn rows
specs/stc/{competitions,shop}/                    → directory rows removed
specs/stc/platform/                               (new overlay: #9001–#9016)
specs/stc/README.md                               (new range #9xxx)
README.md, AGENTS.md, docs/architecture.md, specs/system-architecture.md
.specify/memory/constitution.md                   (1.4.1)
docs/directory-archive.md                         (new run-book)
```

### Source code

```text
src/bjjeire-api/src/main/java/com/bjjeire/api/
  gym/ event/ store/ competition/ deactivation/      DELETE
  web/RetiredDirectoryController.java                ADD (deleted again next release)
  bjjeirecompetition/  + academy suggestions (controller method, service, normaliser)
  account/             academy input without gymId
  registration/        organiser correction without targetGymId
  config/              SecurityConfig, ReadOnlyModeFilter, MongoIndexInitializer, MongoConfig, BjjEireProperties (flags)
  seeder/              SeederCollection, SeederJson
  web/                 FeatureFlag enum
src/bjjeire-api/src/test/...                         directory tests DELETE; new ITs per research R9

src/bjjeire-app/src/
  features/{gyms,bjjevents,stores,competitions}/     DELETE directory parts (keep anything BJJ Éire competitions import, moved first)
  pages/{GymsPage,EventsPage}.tsx                    DELETE
  pages/DirectoryClosedPage.tsx                      ADD
  pages/{CompetitionsPage,ShopPage}.tsx              directory sections removed
  features/account/components/academy-picker.tsx     suggestions + free text
  features/feature-flags/                            removed flags
  config/{paths,route-preload,api-routes,features}.ts, App.tsx, navigation/*
  config/content/*, constants/directoryClosedDataTestIds.ts
  contracts/pact/                                    directory interactions removed; suggestions added
public/sitemap.xml, Caddyfile (X-Robots-Tag)
seeder/data/{gyms,bjj-events,competitions,stores}/    DELETE
seeder/data-test/{gyms,bjj-events,competitions,stores}/ DELETE
```

**Structure decision**: follows the existing slices. Before deleting `features/competitions`, check whether BJJ Éire competition components import from it. Anything shared moves into `features/bjjeire-competitions` first, so the deletion is clean.

### Sibling repos (follow-ups, edited from here, applied by the owner)

- `bjjeire-gitops`: drop `FEATURE_GYMS`, `FEATURE_STORES`, `BJJ_EVENTS`, `GYMS`, `STORES`, `COMPETITIONS` from `apps/base/bjj-eire/app/helmrelease.yaml` and the preview `values-ephemeral.yaml`. Later, remove the seeder Job.
- `bjjeire-deploy`: the same keys in `bjj-eire*/values*.yaml`.
- `bjjeire-tests`: withdraw `gyms.md`, `events.md` and the directory parts of `competitions.md` and `shop.md`. Add `platform.md` with `#9001`–`#9013`. Update the Zod schemas.

## Delivery order (for `/speckit-tasks`)

1. Failing tests: the 410 route, the flags, academy suggestions, the academy input, and the SPA redirects, closure page, navigation and home path.
2. The academy change, suggestions and the `gym:` → `name:` academy-key migration, first, while gyms still exist, so the picker and team points never break.
3. Retire the API: the 410 controller, delete packages, config, seeder, flags.
4. Retire the SPA: delete features and pages, closure page, redirects, Caddy header, sitemap.
5. Contracts: regenerate API types, Pact, intended-break note.
6. Docs, living specs, overlays, constitution 1.4.1, the archive run-book.
7. A coordinated `bjjeire-tests` PR, and the gitops/deploy follow-ups.
8. **Next release** (tracked, not in this PR): delete `RetiredDirectoryController` and the route constants. Drop the archived collections after a week of no reads.

## Complexity Tracking

No violations. The 410 controller is temporary by design (one release), and its removal is a tracked task.
