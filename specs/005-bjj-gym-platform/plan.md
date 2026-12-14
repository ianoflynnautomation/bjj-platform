# Implementation Plan: All-in-One BJJ Gym Platform

**Branch**: `005-bjj-gym-platform` | **Date**: 2026-12-03 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/005-bjj-gym-platform/spec.md`

## Summary

BJJ Éire becomes a hosted platform for gym chains. It offers three modules, Competitions, Merch and Memberships, and the Irish directory is retired.

Each organisation (a chain) gets:

- its own **namespace** on a shared **regional AKS cluster** (EU or US);
- its own **database** on that region's MongoDB replica set;
- its own **staff issuer**;
- its own **Stripe Connect** account, either one central account or one per location.

Athletes use one **platform-wide sign-in**. A new **control plane** service in the EU handles sign-up, plans, billing, provisioning (a Flux `ResourceSet` per region), the operator console, the public competition catalogue and Stripe event routing.

The platform is **AI-native** (Story 8, research R17):

- Every API operation can be marked as an AI tool.
- The assistant calls the API **with the user's own token**, so it can never exceed the user's rights.
- Every change needs confirmation.
- Each tenant serves an MCP endpoint.
- Claude models run in the organisation's region.

The tenant application stays **single-tenant code**: tenancy comes from the deployment, not from every query. That's the main reason this design scales without rewriting today's app. The scaling review is [research.md R0](research.md#r0-architecture-and-scaling-review-of-todays-app).

This is an umbrella. It's delivered as **seven sub-records** (below), each with its own `spec.md`, `plan.md` and `tasks.md`, each built with `/build-feature`. Gyms are onboarded only after all three modules and the launch AI features are done (FR-024).

## Technical Context

**Language/Version**: Java 25 (tenant API and the new control plane) · TypeScript 5.x / React 19 (tenant SPA, platform site and operator console)

**Primary Dependencies**:
- Spring Boot 4, Spring Data MongoDB, Spring Modulith 2.2 (outbox)
- Spring Security: resource server, passkeys (WebAuthn), one-time-token login
- ShedLock (Mongo provider)
- Stripe Java SDK (Connect and Billing)
- Vite 7, MSAL (athlete issuer), Workbox (PWA offline)
- Claude models (Haiku 5.5, Sonnet 5.5) through a regional provider endpoint, chosen by a spike in 012
- An MCP server (streamable HTTP) per tenant

**Storage**:
- MongoDB 8.x through the Percona Operator: a 3-node replica set per region, one database per organisation, PBM backups to regional Blob storage.
- The control-plane database `platform` (EU).
- Documents per `specs/database-contracts/`.

**Testing**:
- JUnit + Testcontainers (Mongo replica set), with property tests for brackets.
- Vitest (SPA, including the offline sync queue with fake IndexedDB).
- Pact (SPA→tenant API, tenant→control plane).
- Playwright in `bjjeire-tests`, with Playwright offline emulation for FR-038.

**Target Platform**:
- AKS (Standard tier) per region with Flux, Istio ambient, a Cloudflare tunnel and external-dns.
- Locally: docker-compose (one tenant + the control plane), or minikube for the ResourceSet.

**Project Type**: two modular monoliths, the tenant app (API + SPA) and the control plane (API + SPA), in this repo. Acceptance tests are in `bjjeire-tests`, infrastructure in the terraform, gitops and deploy repos.

**Performance Goals**:
- A gym owner has a working environment within 15 minutes of sign-up (SC-001).
- Brackets for 500 competitors in under 1 minute (SC-006).
- A recorded result is public within 1 minute (SC-006).
- The 500-competitor competition-day load runs on 3 API replicas.

**Constraints**:
- Tenant data never leaves its region (FR-026).
- No cross-tenant reads (SC-002).
- Hosting cost per tenant below the cheapest plan (SC-009), including AI (SC-015).
- AI processing stays in the tenant's region, and AI never exceeds the user's rights (FR-070, FR-077).
- OpenAPI/Pact gates, path-filtered CI, three themes, GeoJSON `[lng, lat]`.

**Scale/Scope**:
- 50 organisations in year one.
- Up to 200 locations and 20,000 members in one organisation.
- Competitions of up to 1,000 competitors.
- 2 regions.

There are no unresolved NEEDS CLARIFICATION items. Business rules deferred to the sub-records are listed in [research.md](research.md#deferred).

## Constitution Check

_GATE: must pass before research. Re-checked after design._

| Gate | Result | Notes |
|---|---|---|
| Package-by-feature (ADR-0001) | **Pass** | New tenant packages: `organisation`, `location`, `staff`, `membership`, `timetable`, `attendance`, `bracket`. `bjjeirecompetition` becomes `competition` after the directory's package is removed. The control plane is package-by-feature too |
| Wire-shape changes have OpenAPI/Pact/spec updates (ADR-0002) | **Pass, with planned breaks** | Retiring the directory and renaming routes are deliberate breaking changes (`feat!:`), and each sub-record updates its specs, contracts, SPA types and Zod schemas in the same PR. The control plane publishes its own OpenAPI artifact |
| No CI job left out of the aggregator (ADR-0003) | **Pass** | `java_platform`, `platform_image` and `web_platform` jobs join `pr_complete.needs` and `main_complete.needs` |
| Three themes, no ad-hoc strings (ADR-0011, ADR-0008) | **Pass** | Themes unchanged. Tenant name comes from runtime config, shown through `ui-content.ts` placeholders |
| No new cloud stack (`azd`, Cosmos, Container Apps) | **Pass** | AKS + Flux + in-cluster MongoDB stay. The Percona Operator replaces the hand-rolled StatefulSet chart, which needs an ADR |
| Principle V: public reads, authenticated writes | **Violation, justified** | Write kinds change. See Complexity Tracking and ADR-0024 |
| Principle II: a fixed list of shared and feature packages, one API | **Violation, justified** | Adds a second deployable (the control plane). ADR-0021 |
| `VITE_APP_*` baked at build (ADR-0006) | **Violation, justified** | Superseded by runtime config. ADR-0026 |
| Principle IV: test-first, deterministic tests | **Pass, with an advisory tier** | AI safety tests are deterministic and gate PRs. Model-quality tests run advisory, outside the aggregator, as ADR-0005 does for flakes (ADR-0030) |
| A new external dependency on an AI model provider | **Needs an ADR** | ADR-0029. Organisation data stays in its region (FR-077) |

**Gate result**: passes, provided each sub-record's decisions are merged before its first `/build-feature`: ADR-0021 to ADR-0026 and constitution amendment **1.5.0** (principles II and V, the frontend and cloud sections) before **007**; ADR-0027 (release rings) before **008**; ADR-0028 (offline competition-day commands) before **009**; ADR-0029, ADR-0030 and amendment **1.6.0** (which adds principle VI, "AI acts as the user") before **012**. Sub-record 006 shipped as release 2.0.0 with ADR-0020 and the constitution patch 1.4.1, which changed no principle. (Aligned 2026-12-04: the gate had asked for all ten ADRs and principle VI before 007, while the delivery table needs only 0021–0026 for it, and ADR-0029 depends on 012's provider spike.)

**Post-design re-check (after Phase 1)**:
- `data-model.md` keeps one database per tenant and stores no cross-tenant data outside the control plane.
- `contracts/` adds one internal route family (`/internal/v1/*`). It's reachable only from the platform namespace, which is enforced by Istio `AuthorizationPolicy`.
- No new violations. **Pass.**

## Decisions to record (before building)

> Numbering: ADR-0020 was taken by sub-record 006 ([ADR-0020](../../docs/adr/0020-retire-the-irish-directory.md), retiring the directory, with constitution patch 1.4.1), so the platform decisions are ADR-0021 to ADR-0030 (renumbered 2026-12-04).

| ADR | Decision | Changes |
|---|---|---|
| 0021 | A control plane as a second deployable (`src/bjjeire-platform`) | Principle II |
| 0022 | A namespace per organisation on a regional cluster, a database per organisation on a regional replica set (Percona) | Cloud constraints; replaces `bjj-eire-mongodb` |
| 0023 | A platform-wide athlete identity (External ID promoted); the athlete–organisation index in the control plane | Extends 0012, 0019 |
| 0024 | A per-tenant staff issuer: passkeys and one-time links; location-scoped roles; Entra for operators only | Principle V; supersedes 0014's scope (local sign-in becomes the staff issuer's dev mode) |
| 0025 | Stripe Connect Standard with direct charges and an application fee; Connect events routed by the control plane, fetched by the tenant | Extends 0013, 0016 |
| 0026 | Runtime SPA config and tenant branding | Supersedes 0006 |
| 0027 | Release rings across tenants, with a competition-day pin | Extends 0004 |
| 0028 | Offline competition-day commands: an operation log, idempotent by `opId`, conflicts surfaced to staff | New |
| 0029 | AI-native foundation: tools from `x-ai-tool` OpenAPI markings, the assistant uses the caller's token, proposal + confirmation for writes, an MCP endpoint per tenant, a regional Claude provider, metering per organisation | New principle VI |
| 0030 | AI tests: deterministic safety tests gate PRs; model-quality tests are advisory and nightly | Extends 0005's advisory pattern |

Each needs a row in the `AGENTS.md` table. Constitution amendment 1.5.0 updates principles II and V and the frontend and cloud sections, and gives the migration line for in-flight specs: "004 finishes as single-tenant; its account becomes the athlete account in 007". Amendment 1.6.0 adds principle VI with ADR-0029 and ADR-0030, before 012.

## Delivery: sub-records

Each sub-record gets its own `/speckit-specify` → `/speckit-plan` → `/speckit-tasks` → `/build-feature`. This umbrella's `tasks.md` lists only the order and the gates between them.

| # | Sub-record | Spec stories / FRs | Ships to | Depends on |
|---|---|---|---|---|
| 006 | **Retire the Irish directory** | Story 1, FR-001 to FR-004 | Today's single deployment | Nothing. Can start now |
| 007 | **Tenant-ready app**: runtime config; staff issuer and roles; locations; Stripe Connect for existing competitions and merch; ShedLock; cache rules; tenant observability; `bjjeirecompetition` → `competition`; BJJ Éire migrated as organisation #1 | FR-021 to FR-023, FR-025, FR-050, FR-061 (identity half), Story 6 | BJJ Éire, still the only tenant, on the EU cluster | 006, ADRs 0021–0026 |
| 008 | **Control plane and provisioning**: platform site, plans, sign-up, platform billing, the `bjj-eire-tenants` ResourceSet, regional Percona Mongo, the US region, operator console, suspension and closure, release rings, the public catalogue | Stories 2 and 3, FR-010 to FR-020, FR-024, FR-026, FR-031 | EU + US, internal test organisations only | 007, terraform and gitops work |
| 009 | **Competitions hosting**: open entry, check-in and weigh-in, brackets, mats, match scoring, live results, team points per location, offline staff PWA | Story 4, FR-030 to FR-038 | All tenants with Competitions | 007. Its catalogue half needs 008 |
| 010 | **Gym and Insights** (was Memberships): [specs/010-gym-management-insights/](../010-gym-management-insights/spec.md). S0–S2 built 2026-12-14 (records, feature switches, members, plans and timetable). Essentials through S5, then billing, booking, the members' app, point of sale, reports, forecast, member health and agents | `#9200`–`#9339` (provisional), expanding Story 5, FR-040 to FR-047, FR-074 | All tenants whose plan includes the feature | 007. Agents wait for 012 |
| 011 | **Athlete hub**: one page listing an athlete's memberships, sign-ups, results and orders across organisations | Story 7, FR-060, FR-061 | Platform | 008 |
| 012 | **AI foundation and staff assistant**: provider spike, the `assistant` package, `x-ai-tool` markings, proposal and confirmation, the MCP endpoint, metering and allowance, AI audit, safety and quality tests, translation | Story 8 (`#9071`–`#9073`, `#9076`–`#9078`), FR-070–FR-072, FR-076–FR-082 | BJJ Éire first, then all tenants | 007, ADR-0029, ADR-0030 |

AI features that belong to a module are built in that module's sub-record, on top of 012:

| AI feature | Built in | Spec |
|---|---|---|
| Import from another system | 008 (onboarding) | `#9070`, FR-073, SC-012 |
| Competition set-up from a description or rules PDF | 009 | `#9075`, FR-075 |
| Members at risk | 010 | `#9074`, FR-074, FR-078 |
| Story 9 (schedule planner, write-ups, member assistant, trial-booking chat, weekly summary, merch help) | Their own records, after launch | `#9080`–`#9082` |

Sub-records 009, 010 and 012 can run in parallel once 007 has merged. 012 must merge before the AI parts of 008, 009 and 010. **Launch** (sign-up open to outside gyms, FR-024) is a gate after 008, 009, 010 and 012 are done and SC-001 to SC-015 are verified. 011 can follow launch.

### Work in sibling repos (planned here, edited from this container, applied by the owner)

- **`bjjeire-terraform-azurerm-aks`**:
  - the US estate (a module instance);
  - the AKS Standard tier and a `tenants` node pool (D4ps_v6, 2–10 nodes) per region;
  - Blob containers for PBM;
  - the control plane's workload identity, with RBAC limited to `ResourceSetInputProvider` in `flux-system` on each regional cluster;
  - the platform athlete app registration;
  - Key Vault access for tenant secrets.
- **`bjjeire-gitops`**:
  - `apps/base/bjj-eire-tenants` (a ResourceSet modelled on `bjj-eire-previews`, without the TTL janitor);
  - `apps/base/percona-mongodb` (the operator, one cluster CR and PBM);
  - `apps/base/bjj-platform` (EU only);
  - ring tags in each prod overlay;
  - Kyverno policies that require a tenant label, the quota and the default-deny policy on `org-*` namespaces.
- **`bjjeire-deploy`**:
  - a `bjj-eire` chart that can disable the MongoDB subchart and take `tenant.*` values (slug, flags, issuers, Connect mode, ring);
  - a new `bjj-platform` chart;
  - `bjj-eire-mongodb` retired after migration.
- **`bjjeire-tests`**:
  - a new `specs/features/platform.md`;
  - the retired features' acceptance specs withdrawn, keeping their ids;
  - a multi-tenant fixture with two organisations, for SC-002.

## Project Structure

### Documentation (this feature)

```text
specs/005-bjj-gym-platform/
├── spec.md
├── plan.md                  # this file
├── research.md              # R0 scaling review + R1–R16 decisions
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── control-plane-api.md
│   ├── tenant-api-additions.md
│   └── tenant-provisioning-inputs.md
├── checklists/requirements.md
└── tasks.md                 # /speckit-tasks: sub-record order and gates only
```

Each sub-record then writes `specs/features/<feature>.md`, `specs/stc/<feature>/` and `specs/database-contracts/<entity>.md` as its slices ship. New living specs: `platform.md`, `memberships.md`. Updated: `competitions.md`, `shop.md`, `accounts.md`, `admin.md`. Withdrawn: `gyms.md` and `events.md`, plus the directory parts of `competitions.md` and `shop.md`.

### Source code

```text
src/bjjeire-api/src/main/java/com/bjjeire/api/
  organisation/  location/  staff/          # 007
  competition/   (was bjjeirecompetition)   # 007 rename, 009 brackets
  bracket/                                   # 009 (generation, matches, sync, conflicts)
  registration/  account/  product/  order/  # 007 Connect + athlete issuer
  membership/  timetable/  attendance/       # 010 (+ member risk sweep)
  assistant/                                 # 012: tools from x-ai-tool, proposals, confirmation, MCP, metering, AI audit
  memberimport/                              # 008: import jobs, mapping, undo
  common/  config/  web/  audit/  deactivation/
  # removed by 006: gym/ event/ store/ competition/ (directory) and the directory seeder data

src/bjjeire-platform/                        # 008, new Maven module + image
  src/main/java/com/bjjeire/platform/
    organisation/ plan/ billing/ provisioning/ catalogue/
    stripeconnect/ athleteindex/ operator/ config/ common/

src/bjjeire-app/src/features/
  competitions/ (hosting + competition-day PWA)  merch/  account/
  staff/  locations/  memberships/  timetable/  check-in/
  # removed by 006: gyms/ bjjevents/ stores/ competitions directory parts

src/bjjeire-platform-app/                    # 008: platform site, sign-up, operator console, catalogue, athlete hub (011)
```

**Structure decision**: the tenant app keeps the existing feature-slice layout. The control plane follows the same layout in its own module (ADR-0021). There's no new layering.

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
|---|---|---|
| A second deployable (control plane) | Sign-up, billing, provisioning and the catalogue span tenants. The tenant app must hold no cross-tenant data | The same image under a profile could ship operator routes or other tenants' billing data to tenants through one config error |
| Three token issuers (staff per tenant, athlete platform-wide, operator Entra) | The owner's decisions: each chain manages its staff in its own environment, and athletes have one sign-in | One issuer for everyone was rejected by the owner (clarification 2). Entra for gym staff would put gyms' staff outside their own environment |
| Internal routes (`/internal/v1/*`) with a service-token write kind | Forwarding Stripe events and asking for live-data checks need control plane → tenant calls | Polling from tenants to the control plane would add lag and an O(tenants) load on the control plane. Sharing Stripe secrets with tenants would weaken ADR-0013 |
| Runtime SPA config instead of build-time config | One image digest for all tenants (ADR-0004) | An image per tenant breaks promotion by digest and multiplies build time by the number of tenants |
| An advisory AI test tier outside the aggregator | Model output isn't deterministic, so a quality score can't be a merge gate without flakes | Gating on live-model quality would block merges at random. Skipping quality tests would leave SC-014 unmeasured. Safety stays a deterministic gate |
| An offline operation log for competition day | FR-038 (owner chose offline, clarification 5) | Online-only was rejected by the owner. CRDTs are heavier than match results need |
