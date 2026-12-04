# System architecture

**Status**: Living (brownfield)
**Detailed human doc**: [docs/architecture.md](../docs/architecture.md)
**Diagram**: [docs/diagrams/architecture.drawio.svg](../docs/diagrams/architecture.drawio.svg)

BJJ Éire's own Brazilian Jiu-Jitsu competitions, with sign-up and payment, and
BJJ Éire merch. Read-mostly SPA; writes are authenticated. The Irish directory
of gyms, events and stores was retired (spec 006, ADR-0020).

## Runtime topology

```
Browser (MSAL SPA)
  → Cloudflare (DNS, CDN, WAF, Access)
    → Istio ingress (AKS)
      → bjjeire-frontend (Caddy + Vite bundle)
      → bjjeire-api (Java 25 Spring Boot)
           → MongoDB (BJJ Éire competition, account, merch and audit collections)
           → Azure Blob (images)
           → Entra ID (JWT audience bjjeire-api-<env>)
           → Entra External ID (competitor tokens, ADR-0012; Microsoft Graph to delete an account)
           → Stripe API (Checkout Sessions, Refunds; ADR-0013)
           → SMTP relay (sign-up mail; Mailpit locally)
           → OTLP collector
  Stripe → bjjeire-api POST /api/v1/registration/stripe-webhook and /api/v1/order/stripe-webhook (signed)
      → bjjeire-seeder (one-shot Job)
```

This repository **does not provision the cluster**. Azure, Cloudflare, Entra,
and Flux bootstrap live in sibling terraform/gitops repos. This repository
publishes images and contracts to GHCR.

## Containers

| Name | Source | Notes |
|---|---|---|
| `bjjeire-api` | `src/bjjeire-api` | REST, Entra JWT, rate limit, read-only mode |
| `bjjeire-frontend` | `src/bjjeire-app` + `Caddyfile` | `VITE_APP_*` baked at image build |
| `bjjeire-seeder` | `seeder.Dockerfile` | Spring profile `seeder` |

## API shape

Package-by-feature under `com.bjjeire.api.{bjjeirecompetition,registration,account,product,order}`.

| Feature | Route constant | Collection |
|---|---|---|
| BJJ Éire competitions (flag `BjjEireCompetitions`, default off; set-up, public pages, profiles and paid sign-up live) | `/api/v1/bjjeire-competition`, `/api/v1/account`, `/api/v1/registration` | `BjjEireCompetition`, `Account`, `DeletedAccount`, `BjjEireCompetitionRegistration`, `StripeEvent` |
| BJJ Éire merch (flag `Merch`, default off) | `/api/v1/product`, `/api/v1/order` | `Product`, `MerchOrder`, `OrderStripeEvent`, `ShopSettings` |
| Feature flags | `/api/v1/featureflag` | (config) |
| Donate | `/api/v1/donate` | (static) |

List endpoints: `page` (1-based), `pageSize` (1–100).
Envelope: `PagedResponse<T>`. Errors: `ProblemDetail` (`urn:bjjeire`).

Public GET; POST/PUT/DELETE require the admin's Bearer token. BJJ Éire competition routes add a second
token issuer for competitors and one signature-authenticated webhook (ADR-0012, ADR-0013).

## Frontend

React 19 + Vite 7 + TypeScript. Feature folders mirror the API. Paginated
lists use `usePaginatedQuery`. Client-side search filters the loaded page
(acceptance tests therefore search-then-assert count, not "visible on page 1").

Feature flags: `DEFAULT_FLAGS → remote → test overrides`. Failed remote fetch
fails closed and redirects feature routes to `/about`.

## Contracts

- OpenAPI from `OpenApiContractIT` → GHCR `bjjeire-openapi-contract`
- Pact `BjjEireWeb-BjjEireApi.json` → GHCR `bjjeire-web-pacts`
- Breaking OpenAPI change blocks the PR and blocks publish on main

## Spec2Cloud mapping (what not to generate)

| Spec2Cloud default | BjjEire actual |
|---|---|
| Azure Container Apps | AKS + Istio + Flux |
| Cosmos DB (Mongo API) | MongoDB in-cluster |
| `azd up` / `infra/main.bicep` | `bjjeire-gitops` HelmRelease |
| Local Azurite | docker-compose / minikube |

`speckit.verify` locally: compose or minikube port-forward, then Playwright.
`speckit.deploy` is out of this repo's hands — change cluster values in
gitops/deploy, not by adding `azure.yaml` here.

## Quality

See constitution (`.specify/memory/constitution.md`) and ADR-0001…0009.
