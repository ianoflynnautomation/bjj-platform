# BJJ Platform

<p align="center">
  <img src="docs/bjjeire.jpg" alt="Athletes grappling on a mat" width="800" />
</p>

<p align="center">
  <strong>An open-source, all-in-one platform for Brazilian Jiu-Jitsu gyms: competitions, merch and gym management.</strong>
</p>

<p align="center">
  <a href="https://github.com/ianoflynnautomation/bjj-platform/actions/workflows/release.yml"><img src="https://github.com/ianoflynnautomation/bjj-platform/actions/workflows/release.yml/badge.svg" alt="Release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-green.svg" alt="License: MIT" /></a>
  <a href="https://openjdk.org/projects/jdk/25/"><img src="https://img.shields.io/badge/Java-25-007396?logo=openjdk" alt="Java 25" /></a>
  <a href="https://spring.io/projects/spring-boot"><img src="https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot" alt="Spring Boot 4.2" /></a>
  <a href="https://react.dev"><img src="https://img.shields.io/badge/React-19-61DAFB?logo=react" alt="React 19" /></a>
  <a href="https://www.typescriptlang.org"><img src="https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript" alt="TypeScript 7" /></a>
</p>

---

## Contents

- [What it is](#what-it-is)
- [Features](#features)
- [Project status](#project-status)
- [Architecture](#architecture)
- [Quick start](#quick-start)
- [Configuration](#configuration)
- [Development](#development)
- [Testing](#testing)
- [Repository layout](#repository-layout)
- [Release and deployment](#release-and-deployment)
- [Documentation](#documentation)
- [Contributing](#contributing)
- [Security](#security)
- [License](#license)

## What it is

BJJ Platform is hosted software for Brazilian Jiu-Jitsu organisations, from a single gym to a chain with many
locations. One organisation's deployment runs:

- a **Java 25 Spring Boot API** (`src/bjjeire-api`),
- a **React 19 single-page app** served by Caddy (`src/bjjeire-app`), and
- a **MongoDB** replica set, one database per organisation.

Every organisation gets its own namespace and database ([ADR-0022](docs/adr/0022-namespace-and-database-per-organisation.md)).
One web image serves all organisations; each one's name and logo are read at start-up from `/config.json`
([ADR-0026](docs/adr/0026-runtime-spa-config-and-tenant-branding.md)).

BJJ Éire, the project's first organisation, is ordinary tenant data. The platform is not tied to it.

> [!NOTE]
> Earlier versions of this repository were an Irish directory of gyms, events and stores. That directory was retired in
> 2.0.0 ([ADR-0020](docs/adr/0020-retire-the-irish-directory.md)). The repository and package names still say `bjjeire`
> where renaming them would break published contracts ([ADR-0028](docs/adr/0028-infrastructure-carries-the-platform-name.md)).

## Features

Each feature is a separate switch. An organisation's plan decides what it may use. The owner then switches each
feature on for all locations or for chosen ones, or applies the **Essentials** or **Complete** preset
([ADR-0032](docs/adr/0032-per-organisation-feature-switches.md)). A feature that is switched off is hidden in the app and
refused by the API.

| Module       | Feature                                                               | What it does                                                                   | Status      |
| ------------ | --------------------------------------------------------------------- | ------------------------------------------------------------------------------ | ----------- |
| Competitions | Competitions                                                          | Events with divisions, athlete sign-up, Stripe-hosted checkout and results     | Shipped     |
| Merch        | Merch                                                                 | A shop with guest checkout, stock, orders and a sales dashboard                | Shipped     |
| Gym          | Members and plans                                                     | Members, families and payers, plans, freezes and cancellations, hand payments  | Shipped     |
| Gym          | Timetable                                                             | Classes and generated sessions per location                                    | Shipped     |
| Gym          | Attendance                                                            | Check-in by code, app or roll call, and an offline check-in tablet             | Shipped     |
| Gym          | Facility access                                                       | Access windows per plan and an access log                                      | Shipped     |
| Gym          | Belt tracking                                                         | Belt systems, requirements, readiness lists and promotions recorded by coaches | Shipped     |
| Insights     | Dashboard                                                             | One screen for where the gym stands today                                      | In progress |
| Gym          | Billing, Booking, Point of sale, Members' app                         | Recurring payments, class places, front-desk sales, an installable phone app   | Planned     |
| Insights     | Reporting, Attendance analytics, Revenue forecasting, Member insights | Reports, peak hours, year-end forecast, members drifting                       | Planned     |

Every figure Insights shows comes from fixed rules over the organisation's own records. AI may explain a figure but never
produces one ([ADR-0034](docs/adr/0034-insights-fixed-rules-over-rollups.md)).

## Project status

The platform is under active development. The gym-management plan is
[specs/010-gym-management-insights](specs/010-gym-management-insights/spec.md), delivered in slices S0 to S13. Behaviour
that has shipped is described in the living specs under [specs/features/](specs/features/). Releases are listed on the
[releases page](https://github.com/ianoflynnautomation/bjj-platform/releases).

Sign-up for outside organisations opens once every gym slice meets its success criteria.

## Architecture

```mermaid
flowchart LR
    U["Browser<br>SPA"] --> CF["Cloudflare<br>DNS, CDN, WAF"]
    CF --> IN["Istio ingress<br>AKS"]
    IN --> FE["bjj-frontend<br>Caddy serving the Vite bundle"]
    IN --> API["bjj-platform-api<br>Spring Boot"]
    API --> DB[("MongoDB<br>one database per organisation")]
    API --> STRIPE["Stripe<br>Connect"]
    U -.->|"athlete token"| ENTRA["Athlete identity<br>Entra External ID"]
    ENTRA -.->|"JWT"| API
    U -.->|"staff passkey or emailed link"| API
```

- **Package by feature.** Each API feature (`member`, `attendance`, `belt`, `competition`, `order`, …) owns its controller,
  service, DTOs and documents ([ADR-0001](docs/adr/0001-package-by-feature-api.md)).
- **Two kinds of caller.** Staff sign in with a passkey or an emailed link, and the API issues their tokens
  ([ADR-0024](docs/adr/0024-per-tenant-staff-issuer.md)). Athletes use one platform-wide sign-in
  ([ADR-0023](docs/adr/0023-platform-athlete-identity.md)). Athlete tokens never carry staff authority.
- **Contracts are artifacts.** The OpenAPI document and Pact files are published to GHCR, and a breaking change blocks the
  merge ([ADR-0002](docs/adr/0002-contracts-as-oci-artifacts.md)).
- **Events carry ids only.** Domain events go through the Spring Modulith outbox, and listeners are idempotent
  ([ADR-0017](docs/adr/0017-event-publication-registry-outbox.md)).

The full picture, including request and delivery flows, is in [docs/architecture.md](docs/architecture.md).

## Quick start

The fastest way to a running stack is Docker Compose.

### Prerequisites

- Docker with Compose v2
- A `.env` file at the repository root (see [Configuration](#configuration))
- `secrets/mongodb_password.txt`, holding the MongoDB root password

### Run

```bash
docker compose --profile app \
  -f docker-compose.yml -f docker-compose.override.java-local.yml \
  up --build --wait
```

| Service    | URL                            |
| ---------- | ------------------------------ |
| Web app    | <http://localhost:3000>        |
| API        | <http://localhost:5003>        |
| API health | <http://localhost:5003/health> |

### Load the test dataset

```bash
docker compose --profile seed \
  -f docker-compose.yml -f docker-compose.override.java-local.yml \
  run --rm --build seeder
```

Restart the API after seeding, because it caches lists.

### Sign in locally

The local override turns on a development-only sign-in, so you do not need an identity provider. Open
<http://localhost:3000/admin> and choose **Sign in**. The API refuses to start with local sign-in outside the `local`
profile ([ADR-0014](docs/adr/0014-local-organiser-sign-in.md)).

### Stop

```bash
docker compose --profile app \
  -f docker-compose.yml -f docker-compose.override.java-local.yml \
  down
```

## Configuration

Configuration comes from environment variables. Compose reads them from `.env`. Never commit `.env` or anything under
`secrets/`.

### API

| Variable                                                                   | Default                        | Purpose                                                              |
| -------------------------------------------------------------------------- | ------------------------------ | -------------------------------------------------------------------- |
| `SPRING_PROFILES_ACTIVE`                                                   | `production`                   | Use `local` for development                                          |
| `MONGODB_USER`, `MONGODB_DB`                                               | `admin`, `bjj_platform_dev`    | Database user and name. The password comes from `secrets/`           |
| `BJJPLATFORM_ORGANISATION_NAME`, `BJJPLATFORM_ORGANISATION_SLUG`           | `BJJ Éire`, `bjjeire`          | The organisation this deployment serves                              |
| `BJJPLATFORM_ENTITLEMENTS`                                                 | every gym and insights feature | The features the organisation's plan includes                        |
| `FEATURE_COMPETITIONS`, `FEATURE_MERCH`                                    | `true`                         | Deployment switches for the competitions and merch modules           |
| `BJJPLATFORM_STAFF_SIGNINGKEY`                                             | empty                          | EC P-256 JWK that signs staff tokens. Required outside `local`       |
| `BJJPLATFORM_BOOTSTRAP_OWNEREMAIL`                                         | empty                          | The first owner, invited at start-up                                 |
| `ACCOUNT_ISSUER_URI`, `ACCOUNT_AUDIENCE`                                   | placeholders                   | The athlete identity's issuer and audience                           |
| `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_SHOP_WEBHOOK_SECRET` | test placeholders              | Stripe credentials. See [docs/stripe-local.md](docs/stripe-local.md) |
| `SPRING_MAIL_HOST`                                                         | empty                          | SMTP host. When empty, mail is logged instead of sent                |
| `READ_ONLY_MODE_ENABLED`                                                   | `true`                         | Refuses payments while set                                           |

### Web app

The frontend image reads `APP_*` when the container starts and serves them at `/config.json`. `VITE_APP_*` values are
only a fallback for the Vite dev server and tests.

| Variable                                                              | Purpose                                                |
| --------------------------------------------------------------------- | ------------------------------------------------------ |
| `APP_ORGANISATION_NAME`, `APP_LOGO_URL`, `APP_FAVICON_URL`            | Branding                                               |
| `APP_URL`, `APP_API_URL`                                              | Public URL of the site and, when different, of the API |
| `APP_ATHLETE_CLIENT_ID`, `APP_ATHLETE_AUTHORITY`, `APP_ATHLETE_SCOPE` | Athlete sign-in (MSAL)                                 |
| `APP_LOCAL_SIGN_IN`                                                   | Shows the development sign-in. Local only              |

`/config.json` never holds a secret. [docker-compose.yml](docker-compose.yml) lists every variable with its default.

## Development

Development happens in the [dev container](.devcontainer/devcontainer.json), which provides Java 25, Maven, Node.js and
Docker. Open the repository in VS Code and choose **Reopen in Container**, or from a terminal:

```bash
devcontainer up --workspace-folder .
devcontainer exec --workspace-folder . bash
```

Run the API and the SPA separately while you work:

```bash
# API on :8080
mvn -pl src/bjjeire-api spring-boot:run

# SPA on Vite's dev server
cd src/bjjeire-app
npm ci
npm run dev
```

### Workflow

Behaviour changes are spec-driven ([ADR-0010](docs/adr/0010-spec-driven-development-and-agentic-workflows.md)):

1. Write or update the spec under `specs/`, with a requirement id for each behaviour.
2. Update the contract when the API's shape changes.
3. Write a failing test at the tier that owns the behaviour ([docs/testing-strategy.md](docs/testing-strategy.md)).
4. Make it pass, then run the checks below.

[AGENTS.md](AGENTS.md) holds the conventions and guardrails for contributors and coding agents alike.

## Testing

| Suite                          | Command                                                               | Needs                   |
| ------------------------------ | --------------------------------------------------------------------- | ----------------------- |
| API unit tests                 | `mvn -pl src/bjjeire-api test`                                        | JDK 25                  |
| API unit and integration tests | `mvn clean verify`                                                    | Docker (Testcontainers) |
| SPA lint, types, unit tests    | `cd src/bjjeire-app && npm run lint && npm run typecheck && npm test` | Node.js                 |
| SPA integration tests          | `npm run test:integration`                                            | Node.js                 |
| SPA production build           | `npm run build`                                                       | Node.js                 |

Acceptance tests (Playwright) live in the separate `bjj-platform-tests` repository. There is no coverage percentage:
each requirement is owned by one test tier, recorded in `specs/stc/<feature>/traceability.md`.

## Repository layout

```text
.
├── src/
│   ├── bjjeire-api/        # Spring Boot API, one package per feature
│   └── bjjeire-app/        # React SPA (Vite, TanStack Query, Tailwind CSS)
├── seeder/                 # JSON datasets loaded by the seeder profile
├── specs/
│   ├── features/           # living specs: what has shipped
│   ├── stc/                # requirement checks and traceability per feature
│   ├── database-contracts/ # one file per MongoDB collection
│   └── 0NN-*/              # design records for larger changes
├── docs/
│   ├── adr/                # architecture decision records
│   ├── architecture.md
│   ├── ci-cd.md
│   └── testing-strategy.md
├── contracts/              # published API contracts
└── .github/workflows/      # CI, image build and release
```

### Related repositories

| Repository                           | Holds                                                |
| ------------------------------------ | ---------------------------------------------------- |
| `bjj-platform-tests`                 | Playwright acceptance tests and their plans          |
| `bjj-platform-gitops`                | Flux configuration for each cluster and organisation |
| `bjj-platform-deploy`                | Helm charts Flux installs                            |
| `bjj-platform-terraform-azurerm-aks` | Azure infrastructure and identity registrations      |

## Release and deployment

- Commits follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `feat!:`), and
  [release-please](https://github.com/googleapis/release-please) cuts versions from them. API tags are `api-v*` and SPA
  tags `frontend-v*`. See the [changelog](https://github.com/ianoflynnautomation/bjj-platform/releases).
- A pull request merges only when `pr_complete` passes. Path filters decide which jobs run
  ([ADR-0003](docs/adr/0003-path-filtered-ci-with-aggregator-gate.md)).
- On `main`, CI publishes contracts and images to GHCR and promotes image digests
  ([ADR-0004](docs/adr/0004-promote-images-by-digest.md)).
- This repository never deploys. Flux deploys released images from `bjj-platform-gitops`.

The job graphs and failure modes are in [docs/ci-cd.md](docs/ci-cd.md).

## Documentation

| Document                                             | Covers                                                                                |
| ---------------------------------------------------- | ------------------------------------------------------------------------------------- |
| [docs/architecture.md](docs/architecture.md)         | Runtime topology, request flow, delivery flow, repository boundaries                  |
| [docs/adr/](docs/adr/)                               | Why things are the way they are. Read the relevant record before reversing a decision |
| [docs/ci-cd.md](docs/ci-cd.md)                       | Workflows, gates, promotion                                                           |
| [docs/testing-strategy.md](docs/testing-strategy.md) | Test tiers and which one owns what                                                    |
| [docs/contract-testing.md](docs/contract-testing.md) | OpenAPI and Pact                                                                      |
| [docs/stripe-local.md](docs/stripe-local.md)         | Running payments locally                                                              |
| [specs/features/](specs/features/)                   | Shipped behaviour, feature by feature                                                 |
| [docs/README.md](docs/README.md)                     | Full index                                                                            |

## Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md) first. In short:

1. Open an issue to discuss a change in behaviour before you build it.
2. Branch from `main` and keep each pull request to one change.
3. Add a failing test first, and run the checks in [Testing](#testing).
4. Use a Conventional Commit title for the pull request.

## Security

Do not open a public issue for a vulnerability. Report it privately as described in [SECURITY.md](SECURITY.md).

## License

Released under the [MIT License](LICENSE).
