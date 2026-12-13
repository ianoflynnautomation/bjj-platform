# Research: All-in-One BJJ Gym Platform

**Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md) · **Date**: 2026-12-03

Each entry gives the decision, the rationale and the alternatives considered. R17 covers the AI foundation (spec Story 8). R0 is the review the owner asked for: how today's app would scale, and what has to change before it can serve many organisations.

---

## R0. Architecture and scaling review of today's app

### What the app is today

- One Spring Boot API (`src/bjjeire-api`, about 370 classes in 15 feature packages) and one React SPA. The API is built as a modular monolith: Spring Modulith events, with a MongoDB outbox (ADR-0017).
- One deployment per environment: dev, staging and prod clusters in Sweden Central (`aks-bjjeire-*-sdc-01`), installed by Flux from `bjjeire-gitops` using the `bjj-eire` umbrella chart in `bjjeire-deploy`.
- In prod, the API has 2–10 replicas (HPA) and the web image 2–6. MongoDB is one in-cluster StatefulSet: a single-node replica set, a 50 Gi `managed-premium` disk, 1–2 CPU and 1–2 Gi of memory.
- The cluster has one user node pool (`apps`, `Standard_D2ps_v6`, 1–3 nodes), the Free AKS tier, Istio ambient, a Cloudflare tunnel, external-dns, cert-manager, External Secrets and Kyverno.
- Flux Operator `ResourceSet` + `ResourceSetInputProvider` already create a namespace, a quota, a limit range and a HelmRelease for each preview environment (`apps/base/bjj-eire-preview`). That is exactly the mechanism a tenant needs (R2).

### What scales well already

| Strength | Why it matters for the platform |
|---|---|
| A stateless API with virtual threads and HPA | Each tenant's API scales on its own, and the code doesn't change for more traffic |
| Package-by-feature + Modulith events | Memberships and brackets slot in as new feature packages. Cross-feature effects already go through events |
| Mongo outbox and idempotent listeners (ADR-0017) | Safe retries, which offline sync (R9) and Stripe Connect forwarding (R7) both need |
| Flags that fail closed | Plan modules map directly onto flags (R11) |
| Images promoted by digest, plus contracts as artifacts | One image digest can be rolled out to every tenant in rings (R12) |
| ResourceSet-based preview environments | A working, tested pattern for creating a namespace-scoped copy of the app from inputs |

### What blocks or breaks at platform scale

| # | Finding | Where | Effect at scale | Fix (research entry) |
|---|---|---|---|---|
| 1 | MongoDB is a single-node replica set in a StatefulSet | `bjj-eire-mongodb` chart | No high availability, and restores cover the whole disk, not one tenant. One instance per tenant would cost about 1 Gi of memory each | A 3-node replica set per region with one database per tenant, and backups that can restore a single tenant's database (R3) |
| 2 | SPA config is baked in at image build (`VITE_APP_*`, ADR-0006) | `src/bjjeire-app/src/config/env.ts` | Each tenant would need its own image build, which breaks one image digest for all tenants (ADR-0004) | Serve config at runtime from a per-tenant `/config.json`. Supersedes ADR-0006 (R10) |
| 3 | `ApiCache` is in-process with a 5-minute expiry, evicted only on the replica that wrote | `common/ApiCache` | Fine for a read-mostly directory. Wrong for live brackets, check-in, stock and membership state, where readers would see stale data for up to 5 minutes | Don't cache tenant-private or live data. Keep it only for public catalogue reads. Live results use server-sent events (R9) |
| 4 | Six `@Scheduled` sweeps run on every replica with no lock | `HoldSweep`, `OrderHoldSweep`, `EventPublicationSweep`, `AccountInactivitySweep`, `FinancialRecordsSweep`, `PeriodicDeactivationScheduler` | With several replicas, each sweep runs N times at once. That's safe only while every sweep is idempotent, and wasteful. Memberships billing must never run twice | A Mongo-backed scheduler lock (ShedLock's Mongo provider) on every sweep |
| 5 | The rate limiter is in-process, per replica | `config/RateLimitFilter` (Caffeine) | The effective limit is the configured limit × the replica count. Acceptable inside one tenant's namespace; per-tenant fairness comes from namespace quotas (R2) | Keep it. Document the multiplication. Add a per-tenant limit at the ingress gateway |
| 6 | One admin identity: the Entra workforce tenant with the `access_as_writer` scope | `SecurityConfig`, ADR-0012 | Gyms can't manage their own staff | A per-tenant staff issuer (R5). Entra stays for operators only |
| 7 | One Stripe account, with keys in env | `bjjeire.stripe.*` | Money can't go to each gym | Stripe Connect, one platform account, events forwarded to tenants (R7) |
| 8 | Hard-coded BJJ Éire identity: brand, mail sender, `success-url-base`, CORS origin, copy in `ui-content.ts` | config and SPA content | Every tenant would look like BJJ Éire | Tenant settings at runtime: name, logo, sender, origin (R10) |
| 9 | Read-only mode is one global switch | `ReadOnlyModeFilter` | Becomes per tenant automatically, because each tenant has its own deployment | Reuse it as the suspended state (R13) |
| 10 | Observability has no tenant dimension | OTLP, Prometheus | Can't tell which tenant is slow or failing | A `tenant` resource attribute and label, set from the namespace (R14) |
| 11 | The seeder is a one-shot Job of directory data | `bjjeire-seeder` | The directory is retired. Tenants start empty | Remove the directory seed. Bootstrap a tenant with its owner and locations at provisioning |
| 12 | Mail goes through one SMTP relay with one sender | `spring.mail` | Sender reputation is shared, and gyms can't send from their own name | A transactional mail provider with per-tenant sender names and a platform sending domain |
| 13 | AKS is on the Free tier, with a single small node pool | terraform `main.aks.tf` | No uptime SLA, and 3 × D2 nodes can't host 50 tenants | The Standard tier, plus a larger `tenants` node pool per region (R2) |

### The key architectural consequence

Because each tenant gets **its own deployment and its own database** (spec Q1), the application code stays largely **single-tenant**. A request never has to work out which tenant it belongs to, because the deployment already knows. Nothing new is needed to filter queries by tenant, and SC-002 (no cross-tenant leaks) is mostly enforced by the network and database layers rather than by every query.

Only three things are multi-tenant by nature:

- the control plane (R1);
- the athlete identity (R4);
- the public competition catalogue (R8).

They are kept small, and they hold no member data.

---

## R1. Control plane as a separate deployable

- **Decision**: a new Spring Boot module, `src/bjjeire-platform`, built as its own image (`bjjeire-platform`). It runs in the EU region only. It holds the organisation registry, plans, platform subscription billing, provisioning, the operator console API, the public competition catalogue, Stripe Connect event routing and the athlete–organisation index.
- **Rationale**:
  - The tenant API must never hold cross-tenant data. Putting the registry in the same image would ship every tenant's billing state to every tenant.
  - A separate module also keeps operator (Entra) security out of the tenant app.
  - It reuses the same stack, CI templates and contract gates.
- **Alternatives considered**:
  - The same image under a `platform` Spring profile was rejected: profile mistakes would expose operator routes in tenant environments.
  - A third-party control plane (for example, Kubernetes-only operators with no API) was rejected because sign-up, billing and the operator console need a real application.
- **Constitution**: adds a deployable and a top-level module. Needs ADR-0021 and amendment 1.5.0 to principle II.

## R2. Tenant environment: a namespace per organisation on a shared regional cluster

- **Decision**: one production AKS cluster per region (EU: the existing `prod-sdc-01`; US: a new `prod-<us-region>-01`). Each organisation gets:
  - a namespace `org-<slug>`, with a `ResourceQuota` and `LimitRange` sized by plan;
  - Istio ambient, with an `AuthorizationPolicy` that denies all cross-namespace traffic except from the ingress gateway and the platform namespace;
  - a `NetworkPolicy` that denies all by default and allows egress only to the region's MongoDB, Stripe, the mail provider and the identity issuer;
  - its own HelmRelease of the `bjj-eire` chart, without the MongoDB subchart.

  A Flux Operator `ResourceSet` named `bjj-eire-tenants` renders all of this from one `ResourceSetInputProvider` per tenant. This is the same pattern as `bjj-eire-previews`.
- **Rationale**:
  - It reuses a pattern that's already proven in this estate.
  - Creating a namespace and HelmRelease takes 2–5 minutes, inside SC-001's 15 minutes.
  - The cost per tenant is the pods only: roughly 1–1.5 Gi of memory and 0.3–0.5 vCPU for two API replicas and one web replica. That's about €10–25 a month per tenant on a D4ps or D8ps pool, before the database share, which meets SC-009.
  - One faulty tenant is contained by its quota (SC-003).
- **Alternatives considered**:
  - A cluster per tenant was rejected by the owner (spec Q1): about €150–300 a month each, more than 15 minutes to create, and N upgrades.
  - vCluster was rejected: stronger isolation, but more moving parts, and not needed when tenants run our own code rather than theirs.
  - A shared app with a row-level tenant id was rejected by the owner (spec Q1).
- **Sizing note**: Java memory is the main per-tenant cost. Small plans run 1 API replica with a PodDisruptionBudget of 0. Plans with Competitions run 2 replicas, and the operator raises them to 3+ for a competition day (R12). Class Data Sharing (AppCDS) cuts start-up time and memory; GraalVM native is a later option, not part of this plan.

## R3. Data: one database per tenant on a 3-node replica set per region

- **Decision**: in each region, one MongoDB replica set: 3 members across availability zones, run by the **Percona Operator for MongoDB** with **Percona Backup for MongoDB (PBM)**, which backs up to that region's Azure Blob storage.
  - Each tenant gets its own database (`org_<slug>`) and its own database user, whose role is `readWrite` on that database only. Credentials are kept in that region's Key Vault and synced into the tenant's namespace by External Secrets.
  - PBM selective restore brings back one tenant's database without touching others (FR-014).
  - Point-in-time recovery is on.
  - Large tenants can later be moved to a dedicated replica set without changing any code: only the connection string changes.
- **Rationale**:
  - The spec's "own separate data store" is met by a separate database with its own credentials and backups. No query can name another tenant's database, because the user can't open it.
  - One replica set per region keeps memory roughly flat as tenants grow. A StatefulSet per tenant would cost about 1 Gi each.
  - It keeps the replica set ADR-0017 needs.
  - It stays MongoDB in-cluster, as the constitution says.
- **Alternatives considered**:
  - MongoDB Atlas on Azure: managed and with strong backups, but it's a new vendor, and the constitution places MongoDB in-cluster. It stays the fallback if running the operator proves costly, and would need an ADR.
  - Cosmos DB for MongoDB is excluded by the constitution.
  - A Mongo StatefulSet per tenant is too costly.
- **Note for the ADR (ADR-0022)**: say plainly that "separate data store" means a separate database and user on a shared replica set. A dedicated replica set is an operator action for large chains, not a plan feature at launch.

## R4. Athlete identity: one platform-wide issuer

- **Decision**: athletes sign in with the existing account issuer (Entra External ID, ADR-0012) promoted to the **platform athlete identity**: one external tenant, in the EU. It holds only the sign-in identity (email, display name, the `oid` subject). Every tenant API trusts this issuer, with the audience `api://bjjeire-athlete`.
  - Each tenant stores its own athlete records (member, competitor, buyer), keyed by `oid`.
  - The control plane keeps an index of which athlete `oid` has joined which organisation, with no other data (FR-061, Story 7).
- **Rationale**:
  - It's already built and tested in the `account` package. The email claim is the verified email (ADR-0019).
  - One sign-in across every organisation (spec Q2).
  - Entra External ID can't be split by region per user. US athletes' sign-in identity sits in an EU tenant, but their gym data stays in the US region (FR-026). That's acceptable, because the identity record is minimal; it is recorded in ADR-0023.
- **Alternatives considered**:
  - Keycloak per region: self-run and stateful.
  - Auth0 or Clerk: a new vendor and cost per active user.
  - An identity per tenant: rejected by the owner (Q2).

## R5. Staff logins: a per-tenant issuer inside the tenant's environment

- **Decision**: the tenant API becomes the issuer for its own staff (spec clarification 2).
  - **Storage**: staff logins live in the tenant's database (`StaffLogin`, `StaffCredential`).
  - **Sign-in**: passkeys (WebAuthn, through Spring Security's passkey support), with an emailed one-time link as the fallback and for first sign-in. There are no passwords to store, leak or reset.
  - **Tokens**: the tenant issues short-lived JWTs (15 minutes) signed with a per-tenant key held in its Key Vault, plus a rotating refresh cookie that is HttpOnly, SameSite=Strict and scoped to the tenant's host.
  - **Roles**: owner (super-user), manager, coach and front desk. Each role is either organisation-wide or scoped to a set of locations, and enforced in the security config and services (FR-022).
  - **First owner**: created by provisioning from the sign-up email.
  - **Operators**: support access to a tenant is a time-boxed, audited break-glass grant from the control plane, never a standing login.
- **Rationale**:
  - It meets "each gym manages its own staff logins inside its own environment".
  - Passkeys remove the riskiest part of running our own logins, which is storing passwords.
  - Location scoping is native, not bolted on.
- **Alternatives considered**:
  - Keycloak with a realm per tenant: strong, but a heavy stateful dependency in every region.
  - Staff in the athlete issuer: rejected by the owner.
  - Passwords + TOTP: more support burden and more breach risk.
- **Later**: OIDC federation to a chain's own Google Workspace or Entra, as an add-on.
- **Constitution**: principle V changes from "admin Entra JWT + account issuer" to "staff issuer (per tenant) + athlete issuer (platform) + signed webhooks / forwarded events + guest orders". Needs ADR-0024 and amendment 1.5.0.

## R6. Organisation, locations and roles in the tenant

- **Decision**: the tenant database holds one `OrganisationSettings` document (name, slug, region, brand, payment mode) and N `Location` documents (address with GeoJSON `[lng, lat]`, country, IANA time zone, ISO 4217 currency, payment account).
  - Every location-owned record (class, attendance, membership sale, competition payee, merch sale) carries a `locationId`.
  - A location-scoped role filters by `locationId` in the service layer, with a shared guard in `common`.
- **Rationale**: per FR-025 and FR-022. Dates are stored in UTC and shown in the location's time zone. This generalises today's `Europe/Dublin` rule.

## R7. Payments: Stripe Connect, routed through the control plane

- **Decision**:
  - **Accounts**: a platform Stripe account, plus Stripe Connect **Standard** connected accounts. The owner connects them by OAuth onboarding: one for the organisation (central mode) or one per location (per-location mode), as spec Q3/C allows.
  - **Charges**: **direct charges** on the connected account with `application_fee_amount` (competition sign-ups and merch) or `application_fee_percent` (membership subscriptions through Stripe Billing on the connected account). Payouts, refunds and disputes belong to the connected account (FR-021). **Amended for gym memberships by ADR-0033 (2026-12-13):** memberships are not Stripe Billing subscriptions. The tenant owns the schedule and the ledger, and every gym charge carries `application_fee_amount`. Competitions, merch and the platform's own subscription are unchanged.
  - **Webhooks**: Connect webhooks arrive at one control-plane endpoint, `POST /platform/v1/stripe/connect-webhook`. The control plane checks the signature, looks up `event.account` → (organisation, region), and enqueues a forward. Each event is forwarded once, with retries.
  - **Forwarding**: the control plane calls the tenant's internal route `POST /internal/v1/stripe-events` with the event id only, authenticated by mTLS inside the mesh plus a platform service token. The tenant then **fetches the event from Stripe** (`GET /v1/events/{id}` with `Stripe-Account`) and processes it idempotently.
  - **The platform's own subscription billing**: Stripe Billing on the platform account, handled entirely in the control plane.
- **Rationale**:
  - Standard accounts put the gym in charge of its own disputes, which matches "never holds an organisation's money".
  - Fetching the event from Stripe keeps ADR-0013's "the webhook is the only confirmer" guarantee without sharing the webhook secret with tenants.
  - It reuses the `StripeEvent` dedupe store.
- **Alternatives considered**:
  - Express accounts: the platform would carry more dispute liability.
  - Destination charges: the platform becomes the merchant of record.
  - A webhook endpoint per tenant: Connect endpoints are platform-level, and tenants would need the shared secret.
- **ADRs**: ADR-0025 extends ADR-0013 and ADR-0016. The `bjjeireKind` metadata becomes `bjjeireKind` + `orgSlug` + `locationId`.

## R8. Public competition catalogue

- **Decision**:
  - When a tenant publishes, changes or cancels a competition, a Modulith event triggers a `CompetitionListing` push of public fields only (name, dates, city, country, organisation, hosting location, URL, status) to `PUT /platform/v1/catalogue/competitions/{orgSlug}/{competitionId}`, signed with the tenant's service token.
  - The control plane serves `GET /platform/v1/catalogue/competitions?from&country&org`, cached at the Cloudflare edge for 60 seconds.
  - Entering a competition happens on the hosting tenant's site, with the athlete sign-in (FR-037).
- **Rationale**:
  - Only public data crosses regions (FR-026).
  - A push from the tenant keeps the outbox semantics: no lost updates, and idempotent by competition id.
- **Alternatives considered**: the control plane polling every tenant, which grows as O(tenants) and adds lag.

## R9. Competition day: brackets, live results and offline staff devices

- **Brackets**:
  - Single elimination with seeding, or round robin for three or fewer competitors (FR-034).
  - Team-mates are separated in round 1 by spreading each location's competitors across the bracket halves, then quarters.
  - Bracket generation is a pure function with a seed, so the same inputs give the same bracket. It's covered by T1 property-based tests.
  - Generated brackets are a snapshot; staff edits are commands.
- **Live results**:
  - Public pages use **server-sent events** from the tenant API (`GET /api/v1/competition/{id}/live`), with polling every 15 seconds as a fallback. Cloudflare passes SSE through.
  - Live endpoints are never put in `ApiCache`.
  - Fan-out across replicas uses a MongoDB change stream on the `MatchEvent` collection, which the replica set already supports, so every replica's SSE clients get each result within seconds (SC-006 asks for 1 minute).
- **Offline staff devices (FR-038)**:
  - The staff competition-day screens are a **PWA**: Workbox service worker and IndexedDB.
  - Opening a competition online downloads a snapshot: divisions, competitors, brackets, mats and the current match versions.
  - Every staff action is a **command** with a client-generated UUIDv7 `opId`, the `deviceId`, the `staffLoginId`, the target `matchId` or `registrationId`, and the `baseVersion` it was made against.
  - Commands queue in IndexedDB and are sent in batches to `POST /api/v1/competition/{id}/sync`.
  - The server applies each command **idempotently** by `opId`. A command whose `baseVersion` is older than the current version **and** whose result differs is stored as a `SyncConflict` and isn't applied. A command whose result is the same is merged.
  - Staff resolve conflicts on a conflicts screen. Neither result is published until they do.
  - The device shows its offline state and how many commands are waiting.
  - Refresh tokens last long enough for a competition day (12 hours) on staff devices that are marked as competition devices.
- **Rationale**: an operation log with optimistic versions is the simplest model that gives no duplicates and no silent overwrites, without CRDTs or LAN peer sync.
- **Alternatives considered**:
  - CRDTs: over-engineered for match results.
  - Last-write-wins: violates FR-038.
  - Peer-to-peer LAN sync between devices: out of scope. Devices see each other's changes once online.

## R10. SPA served for many tenants: runtime config and branding

- **Decision**: one web image for all tenants.
  - Caddy serves `/config.json`, rendered from env vars on the tenant's HelmRelease: API URL, staff issuer, athlete issuer and client id, org name, logo URL, currency, contact.
  - The SPA loads it before rendering. `env.ts` keeps the same Zod schema, but reads from `config.json` first and falls back to `import.meta.env` for local dev.
  - Copy stays in `ui-content.ts`, using `{orgName}` placeholders instead of "BJJ Éire".
  - The three themes stay (ADR-0011). Tenant branding is limited to name, logo and favicon; there are no per-tenant colour themes at launch.
- **Rationale**: removes finding 2, and keeps promotion by digest (ADR-0004).
- **ADR**: ADR-0026 supersedes ADR-0006.

## R11. Plans and modules as feature flags

- **Decision**:
  - New flags: `Memberships`, `Competitions` (repurposed: now the hosted-competitions module, replacing `BjjEireCompetitions`) and `Merch` (kept).
  - The directory flags `BjjEvents`, `Gyms`, `Stores`, `GymsMap` and `EventsMap`, and the directory meaning of `Competitions`, are removed.
  - The control plane renders a tenant's flags from its plan into the HelmRelease env. A plan change updates the tenant's input, Flux upgrades the release, and the new pods serve the new flags within about 3 minutes (FR-021, #9021).
  - Downgrade guard (edge case): the control plane asks the tenant `GET /internal/v1/modules/{module}/live-data` before switching a module off, and refuses while there are open sign-ups or active memberships.
- **Rationale**: reuses fail-closed flags (constitution V).

## R12. Releases across tenants: rings

- **Decision**:
  - Each tenant input carries a `ring`: `0` for BJJ Éire and the internal test organisation, `1` for early adopters, `2` for everyone else.
  - Each ring has its own image tag in the gitops overlay (`ring0Tag`, `ring1Tag`, `ring2Tag`), and the ResourceSet renders each tenant's HelmRelease with its ring's tag.
  - Promotion is a gitops pull request per ring, after the previous ring has soaked for 24 hours with no SLO breach.
  - Rollback means reverting that ring's tag.
  - Competition-day freeze: a tenant with a competition in the next 48 hours is held on its current version by a `pinUntil` input.
- **Rationale**: meets FR-020 and SC-004, and stays within ADR-0004's digest promotion and the existing Flux PR flow.

## R13. Organisation lifecycle and suspension

- **Decision**: the states are `setting_up → active ↔ past_due → suspended → closing → closed`.
  - `past_due` begins at the first failed platform invoice. The grace period is 14 days, a default the operator can change per organisation.
  - `suspended` sets the tenant's read-only mode on for public writes, shows a notice, pauses member subscriptions, and still lets the owner sign in and pay. **Amended for gym memberships by ADR-0033 (2026-12-13):** pausing a membership is the tenant's own schedule, not Stripe Billing `pause_collection`. The platform's own subscription is unchanged.
  - `closing` stops all recurring billing, emails members, and starts a 30-day data export window.
  - `closed` deletes the namespace, drops the database, removes the backups from retention after 30 more days, and removes the catalogue listings.
  - Suspension during a competition window needs explicit operator confirmation (edge case).
- **Rationale**: meets FR-017, FR-018, FR-019 and FR-023. The defaults for the grace period and retention are recorded here and in the spec's deferred list.

## R14. Observability per tenant

- **Decision**:
  - The OTel resource attribute `bjjeire.tenant=<slug>` is set from the namespace via the downward API.
  - Prometheus relabels `namespace` to `tenant`.
  - Logs get a `tenant` field.
  - The operator console's health view reads the per-tenant availability SLO (FR-017, #9024).
- **Rationale**: finding 10.

## R15. Regions, DNS and addresses

- **Decision**:
  - EU = the existing Sweden Central estate. US = a new estate built from the same terraform module with a US region, its own Key Vault, Blob storage, Mongo and cluster.
  - The control plane and the athlete identity live in the EU only.
  - Addresses: `<slug>.<platform domain>`. Each tenant's HTTPRoute hostname is published by external-dns as a CNAME to its region's Cloudflare tunnel, so routing follows the tenant's region.
  - Own domains (FR-015 "MAY") come later through Cloudflare for SaaS custom hostnames. Not at launch.
- **Rationale**: per FR-026. The platform domain and brand name are a business decision, so the plan uses `<platform domain>` throughout.

## R16. Retiring the Irish directory

- **Decision**:
  - Before the API change, each directory collection (`Gym`, `BjjEvent`, `Store`, `Competition`) is archived to Blob storage with `mongodump`, then dropped once a later release confirms nothing reads it.
  - The API routes `/api/v1/gym`, `/bjjevent`, `/store` and `/competition` (the directory) answer `410 Gone` with a problem document for one release, then are removed.
  - In the SPA, the routes `/gyms*`, `/events*`, `/stores*` and directory competition links redirect to `/directory-closed`. The site map lists only live pages.
  - Packages `gym`, `event`, `store` and `competition`, the matching SPA features and the directory seed data are deleted.
  - `bjjeirecompetition` is renamed `competition` in sub-record 007, once the directory's `competition` package is gone. That's a second breaking change, and it's done in the same contract bump as the tenant routes.
- **Rationale**: Story 1 ships on the current single deployment, ahead of everything else. This is an intentional breaking change under ADR-0002, and the commit is `feat!:`.

## R17. AI foundation: the assistant acts as the user

- **Decision**: a new tenant feature package, `assistant`, built once and used by every module.
  - **Tools come from the API, not hand-written.** Each tenant OpenAPI operation that the assistant may use is marked with an `x-ai-tool` extension: `{ kind: read|write, confirm: true|false, summary }`. Write tools always have `confirm: true`. Tools are generated from that extension, so a new endpoint is an AI capability as soon as it's marked. That's what "AI-native" means here.
  - **Each tool call is an HTTP call back into the tenant API, carrying the user's own staff or athlete token.** The existing `SecurityConfig`, role checks and location scopes apply unchanged (FR-070, SC-013). The assistant has no service identity of its own, and so no rights of its own.
  - **Confirmation.** A write tool first runs in **proposal mode**: a dry run that returns a `ProposedChange` (a diff and a hash) and changes nothing. The SPA shows the proposal. On confirm, the call is replayed with a one-time `X-Confirmation` token bound to the proposal hash, the user and a 5-minute expiry. The API refuses a write marked as AI-originated without a matching token (FR-071).
  - **MCP endpoint.** Each tenant also serves `/mcp` (streamable HTTP), with the same tools and the same token rules. A chain can then use its own AI clients, such as Claude, against its own environment. Write tools still need confirmation, which an MCP client receives as the proposal.
  - **Prompt injection.** Tool results and uploaded content are passed to the model as data, marked as untrusted. The system prompt can't be changed by tenants. No tool widens the user's scope, so the worst case of an injected instruction is an action the user was already allowed to take, and it still needs confirmation. Bulk-export tools are capped at 100 rows per call (FR-082).
  - **Audit.** Each confirmed change writes an `AiAction`: who, request, tool, proposal hash, confirmation time and result (FR-072). It reuses the `audit` package.
- **Model provider**: Claude models through a provider endpoint **in the organisation's region**.
  - The candidates, in order: Claude in Microsoft Foundry (stays in the existing Azure estate), or Claude on AWS Bedrock in EU and US regions over private connectivity.
  - A **spike in sub-record 012** confirms which offers in-region processing for both EU and US, no training on customer data, and a data processing agreement, before ADR-0029 is accepted. I haven't verified current regional model availability; it changes often.
  - The direct Anthropic API is the fallback, if its data residency terms meet FR-077 at the time.
- **Model use**:
  - **Haiku 5.5** (`claude-haiku-5-5`): import column matching, translation, risk-message drafts, classification. Cheap and fast.
  - **Sonnet 5.5** (`claude-sonnet-5-5`): the staff assistant, and competition set-up from a description or rules PDF (structured output validated by the existing division validators).
  - **Opus 5.5**: not used routinely. Reserved for post-launch features where Sonnet's test-set score falls short.
  - Answers stream to the SPA by server-sent events, so the first words appear within 3 seconds (SC-014).
- **Import (FR-073)**:
  - Only the header and 20 sample rows go to the model, which proposes a mapping.
  - The mapping is applied to every row by **deterministic code**, not the model. That keeps the cost flat and member data mostly out of the model.
  - Deduplication is deterministic, by email, phone and normalised name with date of birth.
  - Children without a guardian and rows with no email are flagged.
  - Every imported record carries an `importJobId`, so the whole import can be undone within 7 days.
- **Members at risk (FR-074, FR-078)**:
  - The risk score is **statistical**: attendance over 4 weeks compared with the member's own 12-week baseline, plus past-due status and freezes. It's computed by a nightly locked sweep. The model only drafts the message.
  - Members under 18 are excluded before scoring.
- **Translation (FR-076)**: cached per content version and location language. Waiver translations need an owner's approval before use.
- **Metering (FR-079, SC-015)**:
  - Each model call records input and output tokens and the cost per organisation in `AiUsage`.
  - The plan carries `aiMonthlyAllowance`.
  - A pre-call check refuses once the allowance is used up. Only AI features stop (FR-080).
  - The control plane reads monthly totals for billing and for the operator view.
- **Testing (fits principle IV)**:
  - **Deterministic safety tests** gate every PR (T2): the model is replaced with a scripted fake that tries to over-reach, such as calling another location's tools, skipping confirmation, or following injected instructions. The API must refuse each case (SC-013).
  - **Model-quality tests** use a fixed set of staff requests with expected tool calls or answers. They run nightly and whenever prompts or tool markings change, against the pinned model. They're **advisory**, not in the aggregator, like `atest_analyze` (ADR-0005), because model output isn't deterministic. A score below 80% (SC-014) raises an issue.
- **Retention**: conversations are kept in the tenant database for 30 days, then deleted. AI action records are kept as long as the audit log. Nothing is sent to the provider for training (FR-077).
- **Alternatives considered**:
  - **A separate AI service shared across tenants**: it would hold cross-tenant data and need its own permission model.
  - **Giving the model a service account**: it would bypass role checks.
  - **Hand-written tools per feature**: they drift from the API.
  - **Letting the model transform every import row**: costly, slow, and it sends all member data to the model.
- **Constitution**: amendment 1.6.0 (before sub-record 012) adds principle **VI. AI acts as the user**: every capability is a typed tool from the API, the assistant uses the caller's own token, every write needs confirmation, and organisation data stays in its region. ADR-0029 covers the provider, regions, tools and confirmation. ADR-0030 covers the AI test split between a PR gate and advisory runs.

## Deferred

These are business rules, not design blockers, and get decided in the sub-records:

- The size of the platform fee.
- The plan names and prices.
- Own domains at launch.
- More regions.
- Languages other than English.
- Rankings across organisations.
