# BjjEire Constitution

Living principles for every spec, plan, task list, and agent run in this
repository. These are already true of the codebase and ADRs — they are not
aspirational.

## Core Principles

### I. Spec → Contract → Tests → Code → Cloud

A behavioural change starts as a feature spec under `specs/features/`. The
HTTP and document shapes are contracts (`specs/database-contracts/`, the
published OpenAPI artifact, Pact). Tests are written against those contracts
before implementation. This repository publishes images and contracts; Flux
in `bjjeire-gitops` deploys them using the chart in `bjjeire-deploy`. Agents
must not invent an `azd` / Container Apps / Cosmos topology that this system
does not use.

### II. Package-by-feature (NON-NEGOTIABLE)

The Java API is one flat package per feature (for BJJ Éire competitions
`bjjeirecompetition`, `registration`, for BJJ Éire merch `product`, `order`,
and the public's `account` for both) holding controller, service, DTOs,
domain, mapper, validator, and repository together. Shared code lives only in
`common`, `audit`, `web`, `config`, and `seeder`. New backend types go in their
feature package. See ADR-0001.

From sub-record 007 there are two deployables. The tenant API
(`src/bjjeire-api`) stays single-tenant: one deployment and one database per
organisation, so no query filters by tenant. The control plane
(`src/bjjeire-platform`, ADR-0021) holds only cross-tenant data: the
organisation registry, plans, provisioning, the operator console, Stripe
Connect routing, the public competition catalogue and the athlete index. It
never holds member, competitor or order data, and no tenant image contains its
routes.

From spec 010, the tenant API adds a flat package for each Gym and Insights
feature as its slice ships: `feature`, `member`, `membership`, `timetable`,
`attendance`, `access`, `belt`, `dashboard`, `billing`, `booking`, `memberapp`,
`pos`, `metrics`, `report`, `attendanceanalytics`, `forecast` and
`memberhealth`. Gym money is read and written only through `billing`, and only
its processor adapter imports a processor SDK (ADR-0033). Figures come only from
the `metrics` catalogue (ADR-0034).

### III. Contracts are artifacts, not comments

The served OpenAPI document and the SPA Pact file are published to GHCR and
gated in CI. Renaming a DTO, command, or domain type is a breaking API
change. A PR that changes the wire shape MUST update the feature spec, the
database contract, the SPA types, and the Playwright Zod schemas in
`bjjeire-tests` in the same change set (or an explicit follow-up issue).
See ADR-0002.

### IV. Test-first at the layer that owns the behaviour

- API/domain: JUnit unit tests first, then Testcontainers `*IT` against real
  MongoDB. Never mock Mongo in integration tests.
- SPA: Vitest unit/integration first (`renderWithProviders`, factories).
- Acceptance: Playwright in `bjjeire-tests` against seeded data. Those tests
  are the product's external contract, not this repo's unit suite.

Red → Green → Refactor. Do not ship implementation for a new behaviour
without a failing test already in place.

### V. Public reads, authenticated writes, fail-closed flags

Public reads need no token. Admin writes require the admin's Entra JWT
(`Authorization: Bearer`, scope `access_as_writer`). That rule is the
catch-all: any write not named below needs the admin authority.

Members of the public have one kind of account (ADR-0012, ADR-0019):

- **Account routes** (`/api/v1/account`, `/api/v1/registration`)
  require a token from the account issuer (`ROLE_ACCOUNT`). An account
  holder may read and change only their own account, sign-ups and orders,
  and has no authority over the shop or BJJ Éire competitions. Account routes are governed by `BjjEireCompetitions` OR
  `Merch`; registration routes by `BjjEireCompetitions`. Organiser account
  routes (`/api/v1/account/admin`) need the admin authority and come before
  every account pattern.

Two more kinds of write serve BJJ Éire competitions and merch:

- **The Stripe webhooks** are the writes with no bearer token besides guest
  orders. Each is authenticated by Stripe's signature against its own
  secret: registration's (ADR-0013) and the shop's,
  `/api/v1/order/stripe-webhook` (ADR-0016).
- **Order routes** (`POST /api/v1/order`) take no token (a guest) or a
  valid account token; a present but invalid token answers 401. An order is
  read only by the account it is linked to (`/api/v1/account/orders`) or by
  the admin. `GET /api/v1/order/checkout-status` is public by Stripe
  Checkout session id and returns no personal data (ADR-0019). No route reads
  an order with a key. Product and order admin routes need the admin
  authority.

BJJ Éire competition and registration routes are governed by the
`BjjEireCompetitions` flag, product and order routes by the `Merch` flag, and
account routes by either,
not by read-only mode.

Feature flags fail closed: a failed flag fetch redirects feature routes to
`/about`. Agents must not "fix" that by stubbing flags in production code.

From sub-record 007, three issuers replace the single admin identity, and none
grants another's authority:

- **Staff** sign in to their own organisation's tenant, which is their issuer
  (passkeys or a one-time link; ADR-0024). Roles are owner, manager, coach and
  front desk, organisation-wide or scoped to locations; a location-scoped role
  never reads another location's records. The staff issuer becomes the
  catch-all for writes not named above.
- **Athletes** sign in with the one platform athlete identity (ADR-0023), which
  replaces the account issuer and still maps to `ROLE_ACCOUNT` and nothing else.
- **Operators** sign in to the control plane with Entra only. Their access to a
  tenant is a time-boxed, audited grant from the control plane, never a standing
  login (ADR-0021, ADR-0024).

Stripe Connect events reach a tenant only as an event id forwarded by the
control plane on `/internal/v1/*`; the tenant fetches the event from Stripe
before acting, so the forward alone confirms nothing (ADR-0025). Internal routes
are reachable only from the platform namespace.

From spec 010 (ADR-0032), each rule applying as its slice ships:

- **Kiosk device token.** A front-desk tablet paired by an owner or manager to
  one location gets a revocable device token limited to `CHECK_IN_KIOSK`. It
  is a fourth kind of caller, with no staff authority.
- **Public join and trial.** `POST /api/v1/join` and `POST /api/v1/trial` take
  no token, or an athlete token. They are rate-limited, and confirm no payment.
- **Per-location flags.** A Gym or Insights feature is on at a location only
  when it is entitled, the owner's setting covers that location, and every
  feature it needs is on there. Only `FeatureFlagService` answers this. Off
  everywhere, its routes answer 404 ahead of authentication. On somewhere, a
  record at a location where it is off answers 404.

## Additional Constraints

### Data

- MongoDB document IDs are 24-char hex ObjectIds.
- GeoJSON coordinates are `[longitude, latitude]` — the most common data bug.
- Seeder JSON uses `"isAvailable": false`, never `null`.
- Environments hold full datasets. Never assert a fixture is on page 1 of an
  unfiltered list.

### Frontend

- Two themes: light and dark, applied by `useTheme` (ADR-0031, which
  supersedes ADR-0011). Colours come from the semantic tokens in
  `src/bjjeire-app/src/index.css`, generated from the DTCG tokens in
  `src/bjjeire-app/tokens/`. `PageLayout` stays transparent.
- All user-visible strings live in `src/bjjeire-app/src/config/ui-content.ts`.
- Data test IDs live in `src/bjjeire-app/src/constants/*DataTestIds.ts`.
- `VITE_APP_*` values are baked at image build time (ADR-0006) until sub-record
  007 ships. Then one image serves every organisation and reads its public
  configuration from `/config.json` at runtime (ADR-0026, superseding ADR-0006).
  Neither holds a secret.

### Delivery

- Path filters gate almost every CI job (ADR-0003). A job not listed in
  `pr_complete.needs` / `main_complete.needs` gates nothing.
- `atest_analyze` is advisory and must stay out of aggregators (ADR-0005).
- Images are promoted by digest (ADR-0004).
- Reusable workflows are SHA-pinned to `bjj-platform-ci-templates` (renamed from `bjjeire-ci-templates` with every repository, 2026-12-04).

### Cloud (Spec2Cloud mapping)

This product already has a cloud architecture. Spec2Cloud `verify`/`deploy`
commands that assume `azure.yaml` + Bicep + Container Apps do **not** apply
as-is. Deploy is Flux reconciliation from `bjjeire-gitops`. Local verify is
`docker-compose` / minikube, not Azurite. Document Azure topology in
`specs/system-architecture.md`; do not generate a parallel stack.

From sub-record 007 (ADR-0022): one production cluster per region, a namespace
per organisation rendered by a Flux `ResourceSet`, and one MongoDB replica set
per region (Percona Operator, Percona Backup for MongoDB) holding one database
and one database user per organisation. MongoDB stays in-cluster and stays a
replica set. Tenant isolation is the namespace, the network policies and the
database credentials, never a tenant id in a query. Money goes to each gym's own
Stripe Connect account (ADR-0025); the platform never holds it.

## Development Workflow

1. Read the ADR table in `AGENTS.md` for the surface you are touching.
2. Update or add `specs/features/<feature>.md` and any database contract.
3. Write tests at the owning layer; confirm they fail for the right reason.
4. Implement in the feature package / feature folder.
5. Run the smallest verification: targeted Maven tests, then `npm run lint && npm run typecheck && npm test` for SPA changes.
6. If the OpenAPI surface moved, expect `check_openapi_breaking` and
   `check_frontend_api_compat` to fire — fix the SPA in the same PR.

## Governance

This constitution supersedes local convenience. PRs and agentic reviews
(`spec-review`, `schema-drift`) must check it. Amendments require an ADR,
a constitution version bump, and a migration note for in-flight specs.

### Amendment 1.1.0 (2026-11-13)

Principle V gained competitor routes and the Stripe webhook; principle II
gained three feature packages (ADR-0012, ADR-0013). Migration for in-flight
specs: none needed. A spec that adds a write must say which of the three
kinds it is (admin, competitor, signed webhook); anything else is still an
admin write.

### Amendment 1.2.0 (2026-11-16)

In-house tournaments became BJJ Éire competitions inside the Competitions
feature (ADR-0015). Principle II names the `bjjeirecompetition` package
instead of `tournament`; principle V names the `BjjEireCompetitions` flag
instead of `Tournaments`. Migration for in-flight specs: where a spec says
"tournament" it means a BJJ Éire competition, and its routes, packages and
fields follow ADR-0015. The unbuilt slice 5 work in
`specs/001-tournament-registration/` is re-pointed by
`specs/002-merge-tournaments-competitions/`.

### Amendment 1.3.0 (2026-11-18)

BJJ Éire merch (ADR-0016). Principle II gained the `product` and `order`
packages. Principle V gained guest order routes, read with an order key,
and the shop's webhook as a second signed write; product and order routes
follow the `Merch` flag instead of read-only mode. Migration for in-flight
specs: none needed. A spec that adds a write must now say which of four
kinds it is (admin, competitor, guest order, signed webhook).

### Amendment 1.4.0 (2026-11-29)

One BJJ Éire account for competitions and merch (ADR-0019). Principle V's
competitor routes became account routes (`ROLE_ACCOUNT`, gated by
`BjjEireCompetitions` OR `Merch`), checkout may carry an account token, and
orders are read through the account instead of an order key (ADR-0018
superseded); `checkout-status` is public by Stripe session id; organiser
account routes need the admin authority. Principle II names the `account`
package instead of `competitor`. Migration: nothing is live, so no
data moves. In-flight specs read "competitor account" as "account"; a spec
that adds a write says which of four kinds it is (admin, account, guest
order, signed webhook).

### Amendment 1.4.1 (2026-12-03)

Patch: the Irish directory retired (spec 006, ADR-0020); no principle
changes. Principle II drops the `event`, `gym`, `competition`, `store` and
`deactivation` packages. Principle V drops the public directory reads and
the read-only-mode clause that named the directory; the admin catch-all
stays for the remaining admin writes. Migration: in-flight specs no longer
reference gym, event, store or the competition directory.

### Amendment 1.5.0 (2026-12-04)

The platform (spec 005), ahead of sub-record 007. Principle II gains the
control plane as a second deployable and keeps the tenant API single-tenant
(ADR-0021). Principle V gains the per-tenant staff issuer with location-scoped
roles, the platform athlete identity and Entra for operators only (ADR-0023,
ADR-0024), and Connect events forwarded by id and fetched from Stripe
(ADR-0025). The frontend section moves `VITE_APP_*` to runtime configuration
(ADR-0026); the cloud section records a namespace and database per organisation
(ADR-0022). Each platform rule applies as sub-record 007 ships; today's rules
hold until then. Migration for in-flight specs: 004 finishes as single-tenant;
its account becomes the athlete account in 007. Principle VI ("AI acts as the
user") follows as amendment 1.6.0, with ADR-0029 and ADR-0030, before sub-record 012.

### Amendment 1.5.1 (2026-12-12)

Patch: the competition theme is retired (platform User Story 14, ADR-0031,
superseding ADR-0011); no principle changes. The frontend section names two
themes, light and dark, with tokens generated from DTCG JSON. ADR-0031 takes
the next number after the ADR-0029 and ADR-0030 kept for principle VI.
Migration: in-flight specs that name "light, dark and competition" read
"light and dark"; a saved competition choice opens as dark.

### Amendment 1.7.0 (2026-12-13)

Gym management and insights (spec 010, ADR-0032, proposed). Version 1.6.0
stays reserved for principle VI ("AI acts as the user"), which the umbrella's
AI foundation adds with ADR-0029 and ADR-0030. 1.7.0 records it is not yet
merged.

Principle V gains these:

- **A fourth kind of caller: the kiosk device token.** An owner or manager
  pairs a front-desk tablet to one location. The tablet gets a revocable
  device token limited to `CHECK_IN_KIOSK`: checking in and today's sessions.
  It never reads member lists. It is not a staff login.
- **Two public writes: join and trial** (`POST /api/v1/join`,
  `POST /api/v1/trial`). Both are rate-limited. A join confirms no payment, and
  only a processor event re-read by id confirms one (ADR-0013, ADR-0025,
  ADR-0033).
- **Per-location fail-closed flags.** A spec 010 feature is on at a location
  only when the plan includes it, the owner switched it on there, and every
  feature it needs is on there. A feature off everywhere answers 404 for every
  route in its family, ahead of authentication. Where it is on somewhere, a
  record at a location where it is off answers 404 (ADR-0032).

Principle II gains the spec 010 feature packages: `feature`, `member`,
`membership`, `timetable`, `attendance`, `access`, `belt`, `dashboard`,
`billing`, `booking`, `memberapp`, `pos`, `metrics`, `report`,
`attendanceanalytics`, `forecast` and `memberhealth`. Each package arrives
with its slice.

Each rule applies as its slice ships, and today's rules hold until then.

Migration: flags are now per organisation and per location. A feature flag's
check is the `FeatureFlagService`, never the environment. `Competitions` and
`Merch` keep their deployment source until the control plane writes
entitlements. A spec that adds a write says which kind it is: staff, athlete,
kiosk device, public join or trial, guest order, or processor event.

**Version**: 1.7.0 | **Ratified**: 2026-09-18 | **Last Amended**: 2026-12-13
