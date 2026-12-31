# ADR-0021: A control plane as a second deployable

- **Status:** Accepted (2026-12-04, #330); the control plane itself is not built yet
- **Applied in spec 007 (2026-12-30):** only the tenant's side of one internal route, `POST /internal/v1/stripe-events`, which refuses every call until a platform service token is set. `src/bjjeire-platform`, its image and the operator console wait for the control-plane sub-record.
- **Date:** 2026-12-04
- **Applies to:** a new Maven module `src/bjjeire-platform`, its image `bjj-platform-control-plane`, its OpenAPI artifact, the internal route family `/internal/v1/*` on the tenant API; [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R1, R7, R8, R11, R13. Amends constitution principle II (amendment 1.5.0).

## Context

The product becomes a platform that hosts many gyms (spec 005). Each
organisation gets its own deployment of today's app and its own database
(ADR-0022), so the tenant app can stay single-tenant.

Some things are cross-tenant by nature, and must live somewhere that no
tenant can read:

- the organisation registry, plans and the platform's own subscription billing;
- provisioning (creating, suspending and closing an organisation's environment);
- the operator console API;
- routing Stripe Connect events to the right tenant (ADR-0025);
- the public competition catalogue and the athlete–organisation index.

## Decision

**A second Spring Boot application, `src/bjjeire-platform`, built as its own
image, `bjj-platform-control-plane`, and run in the EU region only.** It holds
the items above and nothing else. It never holds member, competitor or order
data.

- **Same stack and gates.** Java and Spring Boot as the tenant API, the same CI
  templates, its own published OpenAPI artifact, the same contract gates
  (ADR-0002) and the same promotion by digest (ADR-0004). Package-by-feature
  applies inside it (ADR-0001).
- **Talking to tenants.** The control plane calls a tenant only on its internal
  routes (`/internal/v1/*`): forwarded Stripe event ids, module live-data
  checks before a downgrade, break-glass support grants. Tenants call the
  control plane to push catalogue listings. Inside the mesh, Istio
  `AuthorizationPolicy` admits `/internal/v1/*` only from the platform
  namespace, and each call also carries a platform service token.
- **Operators sign in with Entra** (the workforce tenant). That security lives
  only in the control plane, never in a tenant image.

## Consequences

- A tenant image can be given to every organisation without leaking another
  organisation's billing state, plan or registry entry.
- Two deployables to build, test and release. CI gains a second module and a
  second image; the aggregator jobs must include its checks (ADR-0003).
- Cross-tenant features (the catalogue, the athlete hub) are written against the
  control plane's API, never by reaching into a tenant database.
- If someone folds the control plane back into the tenant image (a `platform`
  profile), a profile mistake in one tenant's values exposes operator routes and
  every organisation's billing state there.

## Alternatives considered

- **The same image under a `platform` Spring profile.** Rejected: one wrong
  profile exposes operator routes in a tenant environment.
- **Kubernetes operators with no application API.** Rejected: sign-up, billing
  and the operator console need a real application with its own data.
- **Cross-tenant tables inside each tenant database.** Rejected: it breaks the
  isolation ADR-0022 relies on.
