# Architecture Decision Records

Decisions with lasting consequences for this repository, and the reasoning
behind them. Several look like inconsistencies or gaps from the outside — the
ADR explains why they are deliberate and what breaks if reversed.

Format: [MADR](https://adr.github.io/madr/). One file per decision, numbered
sequentially, never renumbered. Superseding a decision means writing a new ADR
and flipping the old one's status — not editing it.

| ADR | Decision | Status |
|---|---|---|
| [0001](0001-package-by-feature-api.md) | The Java API is organised package-by-feature, not by layer | Accepted |
| [0002](0002-contracts-as-oci-artifacts.md) | OpenAPI and Pact contracts are published to GHCR as OCI artifacts | Accepted |
| [0003](0003-path-filtered-ci-with-aggregator-gate.md) | CI is path-filtered, with a single aggregator job as the branch-protection gate | Accepted |
| [0004](0004-promote-images-by-digest.md) | Images are promoted by digest, never rebuilt for a new tag | Accepted |
| [0005](0005-flake-analysis-is-advisory.md) | Flake analysis is advisory and excluded from the merge gate | Accepted |
| [0006](0006-vite-config-is-baked-at-image-build.md) | Frontend configuration is baked in at image build time | Superseded by [0026](0026-runtime-spa-config-and-tenant-branding.md) as sub-record 007 ships |
| [0007](0007-dark-theme-only.md) | The SPA ships a single dark theme | Superseded by [0011](0011-light-dark-competition-themes.md) |
| [0008](0008-ui-strings-and-test-ids-are-centralised.md) | User-visible strings and test IDs live in central modules | Accepted |
| [0009](0009-audit-report-on-every-pipeline.md) | Every pipeline produces an audit-ready test report | Accepted |
| [0010](0010-spec-driven-development-and-agentic-workflows.md) | Specs are the living contract; agents run through gh-aw | Accepted |
| [0011](0011-light-dark-competition-themes.md) | The SPA has light, dark, and competition themes | Superseded by [0031](0031-light-and-dark-themes-neutral-palette.md) |
| [0012](0012-competitor-identity-second-issuer.md) | Competitor identity is a second token issuer | Accepted |
| [0013](0013-stripe-hosted-checkout-and-webhooks.md) | Entry fees use Stripe hosted checkout, confirmed by signed webhook | Accepted |
| [0014](0014-local-organiser-sign-in.md) | Local development signs the organiser in without Entra (amended: and competitors) | Scope superseded by [0024](0024-per-tenant-staff-issuer.md) as sub-record 007 ships |
| [0015](0015-bjjeire-competitions-inside-competitions.md) | In-house competitions are BJJ Éire competitions inside Competitions | Accepted |
| [0016](0016-bjjeire-merch-guest-checkout.md) | BJJ Éire merch sells to guests, with its own signed webhook | Accepted |
| [0017](0017-event-publication-registry-outbox.md) | After-commit work runs from an event publication registry in MongoDB (a replica set) | Accepted |
| [0018](0018-order-access-key-kept-until-confirmed.md) | An order's access key is kept until the order is confirmed, so the confirmation mail can link to it | Superseded by [0019](0019-one-account-orders-read-through-it.md) |
| [0019](0019-one-account-orders-read-through-it.md) | One BJJ Éire account for competitions and merch; orders are read only through it | Accepted |
| [0020](0020-retire-the-irish-directory.md) | Retire the Irish directory; Competitions and Shop are BJJ Éire's own, old links land on a closure page | Accepted |
| [0021](0021-control-plane-second-deployable.md) | A control plane as a second deployable; the tenant API stays single-tenant | Accepted |
| [0022](0022-namespace-and-database-per-organisation.md) | A namespace per organisation on a regional cluster, a database per organisation on a regional replica set | Accepted |
| [0023](0023-platform-athlete-identity.md) | One platform-wide athlete identity; the athlete–organisation index in the control plane | Accepted |
| [0024](0024-per-tenant-staff-issuer.md) | A per-tenant staff issuer with passkeys and one-time links; location-scoped roles; Entra for operators only | Accepted |
| [0025](0025-stripe-connect-standard-direct-charges.md) | Stripe Connect Standard with direct charges and an application fee; Connect events forwarded by id and fetched by the tenant | Accepted |
| [0026](0026-runtime-spa-config-and-tenant-branding.md) | Runtime SPA config and tenant branding | Accepted |
| [0027](0027-pact-broker-for-contract-verification.md) | Contract verification goes through a Pact Broker container; GHCR still stores the pact | Accepted |
| [0028](0028-infrastructure-carries-the-platform-name.md) | Infrastructure carries the platform name `bjj-platform`; organisation names such as BJJ Éire are tenant data | Accepted |
| [0031](0031-light-and-dark-themes-neutral-palette.md) | The SPA has light and dark themes on a neutral palette | Accepted |
| [0032](0032-per-organisation-feature-switches.md) | Switch each feature per organisation and per location: plan entitlement plus an owner setting | Proposed |
| [0033](0033-gym-billing-ledger-and-processor-port.md) | Gym billing keeps its own schedule and ledger, with payment processors behind a port and Stripe first | Proposed |
| [0034](0034-insights-fixed-rules-over-rollups.md) | Insights are fixed rules over per-tenant rollups, and AI never produces a figure | Proposed |

## Adding one

Copy [`0000-template.md`](0000-template.md), take the next number, and link it
from the table above — and from [AGENTS.md](../../AGENTS.md) if an agent could
plausibly try to reverse it.
