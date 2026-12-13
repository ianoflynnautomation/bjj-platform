# Architecture

BJJ Éire's own Brazilian Jiu-Jitsu competitions, with sign-up and payment, and
BJJ Éire merch. The Irish directory of gyms, events and stores was retired
(spec 006, [ADR-0020](adr/0020-retire-the-irish-directory.md)). React SPA served by Caddy, Java Spring Boot REST API,
MongoDB persistence, deployed to AKS by Flux from a separate GitOps repo.

## Runtime topology

```mermaid
flowchart LR
    U["Browser<br>SPA"] --> CF["Cloudflare<br>DNS · CDN · WAF · Access"]
    CF --> IN["Istio ingress<br>AKS"]
    IN --> FE["bjjeire-frontend<br>Caddy serving the Vite bundle"]
    IN --> API["bjj-platform-api<br>Spring Boot"]
    API --> DB[("MongoDB")]
    SEED["bjj-platform-seeder<br>one-shot Job"] --> DB
    API --> BLOB["Azure Blob<br>images"]

    U -.->|"athlete token"| ENTRA["Athlete identity<br>Entra External ID"]
    ENTRA -.->|"JWT"| API
    U -.->|"staff passkey"| API
    API -.->|"OTLP"| OTEL["OpenTelemetry collector"]

    classDef ext fill:#F3F4F6,stroke:#6B7280
    class ENTRA,BLOB,OTEL,CF ext
```

The SPA and API are separate images behind the same ingress. Staff sign in
with a passkey or an emailed link and the API issues their tokens itself
(ADR-0024); athletes sign in with the athlete identity (MSAL). The API
validates each against its own issuer. Nothing in this
repository provisions the cluster or the edge — see
[repository boundaries](#repository-boundaries).

A detailed, editable version is
[`diagrams/architecture.drawio.svg`](diagrams/architecture.drawio.svg).

## End user flow

A visitor reads BJJ Éire competitions and merch. `GET` of
`/api/v1/featureflag`, `/api/v1/competition`, `/api/v1/product` and
the donate resource needs no account. `/` redirects to Competitions or Shop,
whichever comes first among those switched on, or to `/about` when neither is.
Sign-ups and orders read through the account need an account token; staff
work needs a staff token whose role allows it (FR-001a).

```mermaid
sequenceDiagram
    participant User as Visitor
    participant Edge as Cloudflare
    participant SPA as bjjeire-app
    participant API as bjj-platform-api
    participant DB as MongoDB

    User->>Edge: Open the site
    Edge->>SPA: Serve the bundle through Istio
    SPA->>API: GET /api/v1/featureflag
    API-->>SPA: Return the enabled sections
    SPA-->>User: Show Competitions, Shop or About
    User->>SPA: Open Competitions or Shop
    SPA->>API: GET /api/v1/competition or /api/v1/product
    API->>DB: Read the page
    DB-->>API: Return documents
    API-->>SPA: Return JSON
    SPA-->>User: Render the page
```

The same sequence is on the [README](../README.md#end-user-flow). Edit both
together. How a change is built and shipped is the [delivery flow](#delivery-flow).

## Repository layout

```
pom.xml                      # aggregator
src/
  bjjeire-api/               # Java 25 · Spring Boot 4
    src/main/java/com/bjjeire/api/
    src/main/resources/      # application.yml, application-seeder.yml
    Dockerfile, seeder.Dockerfile
  bjjeire-app/               # React 19 · Vite 7 · TypeScript
    src/
    Dockerfile
seeder/data                  # seed JSON for real data
seeder/data-test             # seed JSON for test environments
tools/images                 # image assets shipped in the frontend container
Caddyfile                    # frontend web server config
docker-compose*.yml          # local and CI stacks
.github/workflows/           # see ci-cd.md
```

## API — package by feature

The Java API is **package-by-feature**, not layered. One flat package per
feature holds its controller, service, DTOs, domain model, validation, mapper,
and repository together:

```
com/bjjeire/api/
  competition/   registration/   account/
  product/              order/
  common/               audit/          web/      config/      seeder/
```

A feature package is self-contained. `product/` holds its controllers, the
`ProductService` interface and `ProductServiceImpl`, the `Product` document,
its DTOs and command records, and the feature's enums (`ProductKind`,
`ProductStatus`) — types that only that feature uses.

**New backend code goes in its feature package**, never in a shared layered
package. See [ADR-0001](adr/0001-package-by-feature-api.md).

| Shared package | Holds |
|---|---|
| `common` | `County`, `Location`, `GeoCoordinates`, `PagedResponse`, `PaginationRequest`, `ApiRoutes`, `ApiCache`, `ValidObjectId` |
| `web` | `ApiExceptionHandler`, `FeatureFlagController`, `DonateController`, `OperationalEndpointController` |
| `config` | Security, Mongo, OpenAPI, rate limiting, read-only mode, request logging, security headers |
| `audit` | Audit trail |
| `seeder` | Seed loading, run under the `seeder` Spring profile |

Controllers stay thin and delegate to services.

### Cross-cutting filters

`config/` registers a filter chain worth knowing about before debugging a
request: `SecurityConfig` (staff and athlete JWT validation), `RateLimitFilter`,
`ReadOnlyModeFilter`, `SecurityHeadersFilter`, `RequestLoggingFilter`, and
`ClientIps` for resolving the caller behind Cloudflare.

`MongoIndexInitializer` creates the indexes the queries use and runs the
stored-document migrations, such as rekeying academies by name. A failure to
build any of those indexes stops startup.

`ApiCache` is an in-process cache with a five-minute write expiry. A write
evicts entries only on the replica that performed it. Other
replicas can serve the previous page until that entry expires.

### Conventions

- **GeoJSON coordinates are `[longitude, latitude]`.** This is the opposite of
  how people say it, and it is the most common data bug in this codebase.
- Paginated endpoints return `PagedResponse` with `PaginationMetadata`.

## Frontend

```
src/bjjeire-app/src/
  features/       competitions · competition-admin · registrations · account · merch · admin · feature-flags
  pages/          one page component per route
  components/     shared UI
  hooks/          usePaginatedQuery and friends
  services/       API clients
  contracts/      Pact consumer tests
  config/         ui-content.ts — all user-visible strings
  constants/      *DataTestIds.ts
  lib/            CVA variants
  types/          generated API types
  testing/        test utilities
```

Conventions the linters do not catch:

- Cross-folder imports use `@/`; same-folder imports stay relative.
- Components are named functions (`export const ComponentName = function ComponentName()`). The React Compiler memoizes them; do not add `memo`.
- **All user-visible strings** live in `config/ui-content.ts`.
- Data test IDs come from `constants/*DataTestIds.ts` — never inline literals.
- CVA variants live in `lib/`.
- **Two themes:** light and dark on a neutral palette with an indigo accent, applied by `useTheme` ([ADR-0031](adr/0031-light-and-dark-themes-neutral-palette.md), superseding ADR-0011). Tokens come from DTCG JSON in `src/bjjeire-app/tokens/`. `PageLayout` stays transparent.
- Paginated lists use `usePaginatedQuery`.
- `useSearchParams` tests need `MemoryRouter` from `react-router`.

The bundle is served by Caddy in the `bjj-platform-frontend` image, with images from
`tools/images` copied in and cached at the Cloudflare edge.

## Contract testing

Two contracts are generated in CI and published as OCI artifacts to GHCR:

```mermaid
flowchart LR
    API["Spring Boot<br>springdoc"] -->|OpenApiContractIT| SPEC["openapi-v1.json"]
    SPA["Vitest Pact tests"] -->|test:pact| PACT["BjjEireWeb-BjjEireApi.json"]

    SPEC --> GATE{"breaking<br>change?"}
    GATE -->|yes| BLOCK["block PR / block publish"]
    GATE -->|no| PUB["publish to GHCR"]
    PACT --> PUB

    SPEC -.->|"gen:api-types + tsc"| COMPAT["frontend compatibility check"]
```

- **OpenAPI** is produced by an integration test (`OpenApiContractIT`) against
  springdoc, so the published spec is the one the running app actually serves.
- **Pact** is the consumer contract the SPA asserts against. Verification
  reads a Pact Broker container ([ADR-0027](adr/0027-pact-broker-for-contract-verification.md)).
  A later service uses the same broker under its own provider name.
- Both are pushed to `ghcr.io/<owner>/bjj-platform-openapi-contract` and
  `bjj-platform-web-pacts`, tagged `<sha>`, `main`, and `latest`.
- A breaking OpenAPI change blocks the PR *and* blocks publish on main.

Details: [ADR-0002](adr/0002-contracts-as-oci-artifacts.md) and
[contract-testing.md](contract-testing.md).

## Configuration

`.env` drives local runs; `secrets/mongodb_password.txt` holds the database
password. Outside `local` the API needs its staff signing key in
`BJJPLATFORM_STAFF_SIGNINGKEY` (a private EC P-256 JWK, from Key Vault), and
`BJJPLATFORM_BOOTSTRAP_OWNEREMAIL` invites the first owner.

The API's own settings live under the `bjj-platform` prefix (spec 009,
[ADR-0028](adr/0028-infrastructure-carries-the-platform-name.md)). Their
environment names are Spring's relaxed form, `BJJPLATFORM_*`, with the hyphens
inside a key removed. The old `BJJEIRE_*` names are not read. Outside the `local`
profile the API refuses to start until the four organisation settings are set.

| Property | Environment name |
| -------- | ---------------- |
| `bjj-platform.tenant` | `BJJPLATFORM_TENANT` (defaults to the organisation slug) |
| `bjj-platform.auth.writer-scope` | `BJJPLATFORM_AUTH_WRITERSCOPE` |
| `bjj-platform.organisation.{slug,name,public-url,mail-sender-name,contact-email}` | `BJJPLATFORM_ORGANISATION_{SLUG,NAME,PUBLICURL,MAILSENDERNAME,CONTACTEMAIL}` |
| `bjj-platform.bootstrap.location.{name,street,postcode,city,region,country,time-zone,currency}` | `BJJPLATFORM_BOOTSTRAP_LOCATION_{NAME,STREET,POSTCODE,CITY,REGION,COUNTRY,TIMEZONE,CURRENCY}` |
| `bjj-platform.seeder.data-root` | `BJJPLATFORM_SEEDER_DATAROOT` |
| `bjj-platform.cors.allowed-origins[n]` | `BJJPLATFORM_CORS_ALLOWEDORIGINS_<n>` |

Settings outside the prefix keep their names: `FEATURE_*`, `STRIPE_*`,
`MAIL_FROM`, `ACCOUNT_*`, `REGISTRATION_*`, `METRICS_PORT`, `SEED_DATASET`,
`CORS_ALLOWED_ORIGIN` and `SPRING_*`. The full list is
[specs/009-bjj-platform-rename/contracts/settings.md](../specs/009-bjj-platform-rename/contracts/settings.md).

**`VITE_APP_*` variables are Docker build arguments**, baked into the bundle at
image build time — not read at runtime. Changing one requires a rebuild, and a
stale value ships a frontend pointing at the wrong API or tenant. See
[ADR-0006](adr/0006-vite-config-is-baked-at-image-build.md).

## Repository boundaries

| Repository | Owns |
|---|---|
| **bjjeire** (this repo) | API, SPA, seeder, their images and contracts |
| [bjj-platform-terraform-azurerm-aks](https://github.com/ianoflynnautomation/bjj-platform-terraform-azurerm-aks) | Azure, Cloudflare, Entra, identities, Key Vault, and the CI variables this repo reads |
| [bjjeire-terraform-gitops-flux-bootstrap](https://github.com/ianoflynnautomation/bjjeire-terraform-gitops-bootstrap) | Flux bootstrap |
| [bjj-platform-gitops](https://github.com/ianoflynnautomation/bjj-platform-gitops) | Everything in-cluster: Flux, Istio, observability, app releases |
| [bjj-platform-deploy](https://github.com/ianoflynnautomation/bjj-platform-deploy) | The `bjj-platform` umbrella Helm chart |
| [bjj-platform-tests](https://github.com/ianoflynnautomation/bjj-platform-tests) | Playwright suites this repo's CI calls |
| [bjj-platform-ci-templates](https://github.com/ianoflynnautomation/bjj-platform-ci-templates) | Reusable workflows and composite actions |

This repository publishes **images and contracts**. It does not deploy them —
Flux does, from `bjj-platform-gitops`, using the chart from `bjj-platform-deploy`.
A code change reaching production is three repositories' worth of movement.

## Delivery flow

`ci-pr.yml` decides whether a pull request can merge. `ci-main.yml` publishes
what this repository owns. Neither workflow deploys to a cluster.

```mermaid
sequenceDiagram
    participant Dev as Developer
    participant PR as ci-pr.yml
    participant Main as ci-main.yml
    participant GHCR as GHCR
    participant Rel as release.yml
    participant Flux as Flux
    participant Git as bjj-platform-gitops

    Dev->>PR: Open a pull request to main
    PR->>PR: Path filters, then the merge gates
    PR-->>Dev: pr_complete
    Dev->>Main: Merge to main
    par Contracts and images
        Main->>GHCR: Publish OpenAPI and Pact
    and
        Main->>GHCR: Push image digests
        Main->>GHCR: Tag the accepted digests :main
    end
    Rel->>GHCR: Retag :main as vX.Y.Z and latest
    Flux->>GHCR: Select the highest vX.Y.Z tag in policy range
    Flux->>Git: Commit the dev overlay tag onto main
    Git-->>Flux: Reconcile the dev HelmRelease
    Dev->>Git: Open a pull request for the staging or prod tag
    Git-->>Dev: Review and merge
    Git-->>Flux: Reconcile that cluster
```

Ephemeral acceptance sits between the image push and the `:main` tag when
`ACCEPTANCE_AKS_ENABLED` is true. While that flag is off, a skipped acceptance
still allows the tag. Contract publish does not wait for the image build, and
the image build does not wait for contract publish.

`release.yml` retags `:main` as `vX.Y.Z` and `latest` only when release-please
cuts a release. It does not wait on `ci-main.yml`. If `:main` is missing, that
job fails and is re-run after promotion. The dev ImagePolicy matches
`^vX.Y.Z$`, so a `:main` tag alone does not move the cluster.

Image automation is installed only on the dev cluster
(`kubernetes/apps/overlays/aks-bjj-platform-dev-sdc-01`). `ImageUpdateAutomation`
checks out `main`, commits `chore(flux): update bjj-platform image tags`, and
pushes that branch. There is no Flux pull request to review. Staging and prod
overlays carry `$imagepolicy` markers, and their kustomizations do not install
the automation. A person opens the pull request that changes those tags.
After it merges, Flux on that cluster reconciles the HelmRelease.

The sequences to edit when a CI job is added or removed are
[CI PR](ci-cd.md#ci-pr-sequence) and [CI Main](ci-cd.md#ci-main-sequence).
Each one is followed by the job DAG in the same file. Keep this picture at the
workflow boundary. The same sequence is on the
[README](../README.md#delivery-flow). Edit both together.

## Where to go next

- [ci-cd.md](ci-cd.md) — CI PR and CI main sequences, job graphs, and path filters
- [adr/](adr/) — why the platform is shaped this way
- [contract-testing.md](contract-testing.md) — Pact and OpenAPI workflow
- [acceptance-ci-debug.md](acceptance-ci-debug.md) — debugging a red acceptance job
- [cutover-checklist.md](cutover-checklist.md) — release cutover steps
