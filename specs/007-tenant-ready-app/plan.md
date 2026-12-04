# Implementation Plan: Tenant-Ready App

**Branch**: `007-tenant-ready-app` | **Date**: 2026-12-04 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/007-tenant-ready-app/spec.md` (sub-record 007 of [005](../005-bjj-gym-platform/spec.md))

## Summary

Make today's single site ready to run once per organisation, with BJJ Éire as an ordinary organisation. Six slices, each its own pull request and each leaving `main` releasable ([research R1](research.md#r1-delivery-in-slices)):

1. **Rename**: BJJ Éire competitions become simply "competitions" (package, routes, flag); the old route is removed.
2. **Runtime config and branding**: `/config.json` served by Caddy; name and logo come from settings, never code.
3. **Correct on several copies**: ShedLock on every sweep, public-only caching, a `tenant` tag on logs, metrics and traces.
4. **Organisation and locations**: `OrganisationSettings`, `Location`, `locationId` on every competition, sign-up, product and order; an idempotent start-up data move.
5. **Staff issuer and roles**: passkeys and one-time links, the tenant's own JWTs, the FR-001a role table, the FR-001b personal-details rule, 8-hour support grants; Entra workforce tokens retired from the tenant API.
6. **Payments on the organisation's own account**: Stripe Connect Standard direct charges, central or per location, one fee rule at 0%, events re-read from Stripe by id.

## Technical Context

**Language/Version**: Java 25 (API) · TypeScript 5.x / React 19 (SPA)

**Primary Dependencies**: Spring Boot 4.2.0, Spring Security (OAuth2 resource server; WebAuthn added in slice 5), Spring Data MongoDB, Spring Modulith events, stripe-java 34.2.0, OpenTelemetry starter, Micrometer Prometheus; new: ShedLock (Mongo provider). SPA: Vite, MSAL (athletes only after slice 5), Zod

**Storage**: MongoDB replica set, one database per organisation (ADR-0022). New collections in [data-model.md](data-model.md); existing collection names unchanged

**Testing**: JUnit + Testcontainers (API) · Vitest with MSW (SPA) · Playwright in `bjjeire-tests`

**Target Platform**: AKS via Flux (`bjjeire-gitops`, `bjjeire-deploy`) · local docker compose. Environments are torn down; nothing is live

**Project Type**: Modular monolith (API + SPA in this repo; acceptance in `bjjeire-tests`). The control plane (`src/bjjeire-platform`) is **not** built here; it is sub-record 008

**Performance Goals**: role and location changes apply within 1 minute (FR-005); branding changes within 5 minutes (SC-007)

**Constraints**: OpenAPI/Pact gates; path-filtered CI; light, dark and competition themes; GeoJSON `[lng, lat]`; one image digest for every organisation (ADR-0004, ADR-0026); no secret in `/config.json`

**Scale/Scope**: one organisation (BJJ Éire placeholder) with one location at launch; the code must hold for many organisations, several locations each, several API replicas each

## Constitution Check

*GATE: Must pass before research. Re-checked after design.*

Constitution 1.5.0 (amendment 2026-12-04): the platform rules apply as 007 ships.

- [x] **I. Spec → Contract → Tests → Code → Cloud**: spec clarified; contracts in [contracts/](contracts/); each slice starts with failing tests (research R11); new collections get `specs/database-contracts/` files in their slice
- [x] **II. Package-by-feature (ADR-0001, ADR-0021)**: new feature packages `organisation` and `staff`; `bjjeirecompetition` renamed to `competition`; no cross-tenant code in the tenant API
- [x] **III. Contracts are artifacts (ADR-0002)**: two intended breaks (rename, workforce tokens) recorded in `contracts/openapi-accepted-breaks.txt` and released as `feat!:`; everything else additive
- [x] **IV. Test-first at the owning tier**: role/location matrix generated as T2; lock and cache rules as T1 guards; T6 scenarios listed in the spec
- [x] **V. Public reads, authenticated writes, fail-closed flags (ADR-0012, ADR-0023, ADR-0024, ADR-0025)**: staff tokens from the tenant's own issuer; athlete tokens get no staff authority; refusals by default (FR-001a "anything not listed is refused"); only a re-read Stripe event confirms a payment
- [x] **No new CI job left out of the aggregator (ADR-0003)**: none planned; if slice 2 adds a config-render check it joins `pr_complete`
- [x] **Themes and copy (ADR-0011, ADR-0008)**: new pages use content files and test-id constants; organisation name filled into copy from config
- [x] **Cloud**: AKS, Flux, Mongo only; no new cloud stack. Gitops and deploy values change alongside slices 1, 2, 3 and 6
- [x] **Images by digest (ADR-0004) and runtime config (ADR-0026)**: one frontend image; `VITE_APP_*` replaced by `/config.json`

**Post-design re-check**: passes, with one recorded deviation (below).

## Project Structure

### Documentation (this feature)

```text
specs/007-tenant-ready-app/
├── spec.md
├── plan.md              # this file
├── research.md          # R1–R12
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── api-changes.md
│   └── spa-and-config.md
├── checklists/requirements.md
└── tasks.md             # /speckit-tasks
```

Living specs updated as slices ship: `specs/features/competitions.md` (its BJJ Éire section becomes the competition feature itself, slice 1), a new `specs/features/platform.md` with `specs/stc/platform/` (slices 2–6), and `specs/database-contracts/{organisation-settings,location,staff-login,…}.md`.

### Source Code

```text
src/bjjeire-api/src/main/java/com/bjjeire/api/
├── competition/          # renamed from bjjeirecompetition (slice 1)
├── registration/         # locationId, payee and fee on payments (4, 6)
├── product/, order/      # locationId (4); payee and fee, refunds on the payee (6)
├── organisation/         # NEW: OrganisationSettings, Location, LocationGuard, payments settings, data move (4, 6)
├── staff/                # NEW: StaffLogin, passkeys, links, sessions, token service, SupportGrant, StaffView (5)
├── config/               # SecurityConfig role table, RoutingJwtDecoder + staff issuer, ShedLock, tenant tags (2, 3, 5)
└── common/               # StripeMetadata orgSlug/locationId, ApiCache rule (3, 6)

Caddyfile                 # repo root: serves /config.json (2)
src/bjjeire-app/
├── Dockerfile            # renders /config.json from APP_* at container start (2)
└── src/
    ├── config/env.ts                  # validates /config.json (2)
    ├── features/competitions/, features/competition-admin/   # renamed (1)
    ├── features/staff/                # NEW: sign-in, staff management (5)
    ├── features/organisation/         # NEW: locations, settings, payments (4, 6)
    └── lib/staff-auth.ts              # replaces lib/admin-auth.ts (5)

seeder/data/              # organisation, location, staff logins for the test dataset (4, 5)

# sibling repos (edited from here, never applied)
bjjeire-gitops            # flag rename, APP_* values, tenant label, platform fee value
bjjeire-deploy            # frontend chart env for /config.json
bjjeire-tests             # specs/features/platform.md scenarios; competition route rename
```

**Structure Decision**: follow the existing feature slices; two new feature packages (`organisation`, `staff`) mirrored in the SPA. No new top-level layout and no new deployable.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| The tenant API receives Stripe Connect webhooks directly (ADR-0025 routes them through the control plane) | The control plane is sub-record 008; with one organisation the platform's Connect webhook has exactly one destination | Building the control plane's router in 007 pulls 008's deployable, namespace and mesh policy forward. Mitigation: the tenant still re-reads every event from Stripe by id (ADR-0013 holds), and processing sits behind `/internal/v1/stripe-events`, so 008 only moves the signature check and the secret |
| Stored collection names keep `BjjEire…` after the rename | Collection `Competition` still holds the archived directory data until spec 006 T056 drops it | Renaming now would collide; a later record renames once the archive is gone |
