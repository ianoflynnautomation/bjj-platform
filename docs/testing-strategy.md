# Testing Strategy Specification

**Product**: BjjEire (Irish BJJ directory)
**Status**: Living
**Applies to**: `src/bjjeire-api`, `src/bjjeire-app`, `specs/`, CI in this repo, and the Playwright suite in `bjjeire-tests`
**SSOT for behaviour**: [specs/](../specs/) — not this file
**Constitution**: [.specify/memory/constitution.md](../.specify/memory/constitution.md)
**Related**: [ADR-0010](adr/0010-spec-driven-development-and-agentic-workflows.md) · [ADR-0002](adr/0002-contracts-as-oci-artifacts.md) · [ADR-0005](adr/0005-flake-analysis-is-advisory.md) · [contract-testing.md](contract-testing.md) · [ci-cd.md](ci-cd.md)

This document is the **testing** contract: which layer owns which assertion, how agents turn a spec into a failing test then green code, and which modern practices this stack adopts versus which it must not invent.

Choosing a test: read **Agent entry** below and stop. Writing the file: `.claude/rules/testing.md`. The rest of this file is budgets, layouts, and changes to the strategy. There is no line-coverage percentage.

It describes **current practice** (what the tree already does) and **target practice** (what agents may add when a feature needs it). Target items are labelled **ADOPT WHEN**. Do not introduce jqwik, OpenAPI-generated MSW, or screenshot baselines as drive-by refactors.

---

## Agent entry

One requirement issue has one owning tier. Record it on the **Owns** line in `specs/stc/<feature>/spec.md` and as the row in `traceability.md`. A higher tier may add one happy-path smoke. It does not repeat the matrix. Constitution principle IV: write the failing test first. Never mock Mongo in an `*IT`.

| If the behaviour is… | Own it at | Do not also |
|---|---|---|
| A pure function or an invariant over in-memory data | T1 or T3 | Repeat the matrix in T2, T4, or T6 |
| HTTP status and ProblemDetail for a bad query param | T1 MockMvc, or T2 once | Both with the same assertion |
| Mongo filter, index, or GeoJSON persist and read | T2 | Mock Mongo, or an in-memory Mongo |
| A page talks to the API and shows cards | T4, with MSW | Mock the card from the page test |
| A card renders a name or a link from a DTO | T3 | Drive that DTO through Playwright |
| A visitor can isolate one seeded record in a real browser | T6, one journey | Every filter combination in Playwright |
| An OpenAPI path or a DTO field is renamed | T0 | A comment in a controller |

| Tier | Owns | Does not own | Where the test goes |
|---|---|---|---|
| T0 Contract | Wire shape, auth on writes, pagination envelope, ProblemDetail, DTO names | UI layout, Mongo indexes, React state | OpenAPI gate, Pact, generated types |
| T1 Java unit | Business rules, mapping, 400/404 with a mocked service | Spring context, Mongo, network | `*Test`. `mvn -pl src/bjjeire-api test` |
| T2 Java integration | Real queries, indexes, audit on write, JWT writer vs reader | Mockito of Mongo, repeating every T1 case | `*IT` extends `MongoIntegrationTest`. `mvn verify` |
| T3 SPA unit | Pure utils, a presentational component from a DTO | Network, MSW, the page plus the router | `*.unit.test.{ts,tsx}`. `npm test` |
| T4 SPA integration | Page loading, empty, error, list, filter query string | `vi.mock` of children or of `@/lib/api-client`, screenshots | `*.integration.test.{ts,tsx}`. `npm run test:integration` |
| T5 In-repo browser | What jsdom cannot do: visible focus, real Tab order | Journeys, page a11y audits, the API contract | `*.browser.test.{ts,tsx}`. Keep this set tiny |
| T6 Acceptance | One seeded visitor journey, axe, live Zod | Calculator arithmetic, unfiltered "item 1" | Playwright in `bjjeire-tests` |
| T7 Flake evidence | A 90-day verdict for a human | Merge gating | `atest_analyze`. Never in `pr_complete` |

Stop here unless you are changing this strategy. Speed budgets are §2. How to write the file is `.claude/rules/testing.md`.

---

## How to read this

| Signal | Meaning |
|---|---|
| **Current** | Already true of the codebase and CI. Follow it. |
| **STC overlay** | New machine-readable check catalog under `specs/stc/`. Required for new behaviour. |
| **ADOPT WHEN** | High-value enhancement. Add it with the feature that needs it, plus tests. Do not sprinkle it everywhere. |
| **Do not** | A reversal of an ADR, the constitution, or a known production failure mode. |

A failing test is never "just flaky" until the spec and the code have both been checked. The spec decides whether the code is wrong or the spec must change. Agents do not silently weaken assertions to go green.

---

## 1. Spec-Driven Architecture (`docs/specs/stc` → `specs/stc/`)

Generic Spec-To-Code / Spec-To-Check (STC) literature uses a tree named `docs/specs/stc/`. **This repository does not put executable specs there.**

Living specifications already live in [`specs/`](../specs/) ([ADR-0010](adr/0010-spec-driven-development-and-agentic-workflows.md)). `docs/` is human documentation and is `paths-ignore`d by CI. Putting the check catalog under `docs/specs/stc/` would create a second SSOT and hide it from change detection.

| Generic SDD path | This repository |
|---|---|
| `docs/specs/stc/<feature>/spec.md` | Behavioural SSOT: `specs/features/<feature>.md`. Check catalog: `specs/stc/<feature>/spec.md` |
| `docs/specs/stc/<feature>/contract.yaml` | `specs/stc/<feature>/contract.yaml` plus `specs/database-contracts/<entity>.md` plus the served OpenAPI document |
| Traceability matrix | `specs/stc/<feature>/traceability.md` |
| Constitution / templates | `.specify/memory/constitution.md`, `.specify/templates/` |

**Rule**: `specs/features/<feature>.md` remains the narrative SSOT. `specs/stc/<feature>/` is the **executable check overlay** — IDs, Gherkin, contract pointers, and the AC → test → code map. Do not copy the user story twice. If they disagree, the feature spec wins and the overlay is updated in the same PR.

The layout is [specs/README.md](../specs/README.md). Each feature overlay is `spec.md`, `contract.yaml`, and `traceability.md`.

New numbered Spec Kit slices (`specs/00N-slug/`) still follow `.specify/templates/`. When that slice lands as a living feature, add `specs/stc/<feature>/` in the same change. Do not maintain two conflicting behavioural specs for the same capability.

### 1.2 Overlay

Copy [`.specify/templates/stc-check.template.md`](../.specify/templates/stc-check.template.md). Worked example: [`specs/stc/gyms/`](../specs/stc/gyms/).

`contract.yaml` holds routes, auth, filters, and flags. It does not repeat the stored document or the served OpenAPI document. A requirement issue with no `traceability.md` row is unfinished. Behaviour with no requirement issue is unspecced: update the feature spec first.

### 1.3 Loop

1. Read the constitution, the ADR row in `AGENTS.md`, the feature spec, the database contract, and `specs/stc/<feature>/`. Create the overlay from the template when it is missing.
2. Write the failing test for the requirement issue. Red must be the assertion, not a missing import.
3. One tier owns the behaviour. See the Agent entry.
4. If a faithful implementation stays red, stop. Do not silently change the test or the spec.
5. Run the command for that tier. Do not run `mvn clean verify` for a CSS change.
6. The same change adds the traceability row.

## 2. Speed budgets

The tier matrix and the decision table are in the Agent entry above. These are targets, not CI timeouts. CI job names for each tier stay in [docs/ci-cd.md](ci-cd.md).

| Tier | Per-test target | Suite target locally |
|---|---|---|
| T1 Java unit | < 5 ms | seconds |
| T2 Java IT | seconds (container reused per JVM) | 1–3 min warm |
| T3 Vitest unit | < 50 ms | seconds |
| T4 Vitest integration | < 500 ms | tens of seconds |
| T5 Vitest browser | < 2 s | small N |
| T6 Playwright | seconds, retry-hostile | 10–20 journeys, not 200 |

`MongoIntegrationTest` shares one Mongo container and one Spring context across `*IT` classes. Do not add `@DirtiesContext` without a measured reason — it destroys that budget.

---

## 3. Writing the test

`.claude/rules/testing.md` and `src/bjjeire-app/src/testing/README.md`.

## 4. Changing this strategy

ADOPT WHEN, not during an ordinary feature:

- Check MSW against the served OpenAPI when a DTO churns more than once in a series. Pact stays the consumer intent. Publish it to the Pact Broker and verify the provider from there, including a later service. See [contract-testing.md](contract-testing.md) and [ADR-0027](adr/0027-pact-broker-for-contract-verification.md).
- Add jqwik or fast-check when changing pricing, GeoJSON order, or pagination clamp. Keep the named examples. Do not add the dependency before the first property.
- A red CI job is a code bug, a spec change, selector drift, or a flake. Fix that one. Do not auto-merge, skip, quarantine, retry T1 or T3, or weaken Pact or the OpenAPI gates.

## 5. Done

| You changed | Run |
|---|---|
| Java service or controller | `mvn -pl src/bjjeire-api -Dtest=…Test test` |
| Java repository, query, or OpenAPI | `mvn -pl src/bjjeire-api -Dit.test=…IT verify` |
| SPA util or card | `npm test` in `src/bjjeire-app` |
| SPA page or API client | `npm run test:integration` |
| Visible focus or Tab order | `npm run test:browser` |
| Wire shape | `check_openapi_breaking`, `check_frontend_api_compat`, `npm run test:pact` |
| API, SPA, seeder, Compose, Caddy, or Dockerfiles | `compose_smoke` runs on the pull request. The `run-smoke` label forces it |

A behaviour change is done when the feature spec and the overlay match, the failing test went green at the owning tier, the traceability row exists, and the command above was run. A wire change also updates the database contract, the SPA types, Pact, and the `bjjeire-tests` Zod schemas.

## Do not

- Embedded or in-memory Mongo in an `*IT`
- `atest_analyze` in `pr_complete` or `main_complete`
- A second behavioural spec under `docs/specs/stc/`
- Playwright in this repo that repeats `bjjeire-tests`
- `vi.mock` of the API client in an integration test
- Generated CSS or XPath selectors
- Asserting an unfiltered page-1 membership against a full dataset
- `"isAvailable": null` in seeder JSON
- GeoJSON as `[latitude, longitude]`
- A silent spec edit to match a bug, or a silent test edit to match accidental code
