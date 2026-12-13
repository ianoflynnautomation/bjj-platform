# Implementation Plan: Gym Management and Insights

**Branch**: `010-gym-management-insights` | **Date**: 2026-12-13 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/010-gym-management-insights/spec.md`. It expands the umbrella's Memberships sub-record ([specs/005-bjj-gym-platform/plan.md](../005-bjj-gym-platform/plan.md) § Delivery) into the Gym and Insights modules.

## Summary

Turn the tenant API and SPA into a gym management product whose every part is a switch. Gyms that want little get **Essentials** (members, plans, timetable, attendance, belts, a today dashboard). Chains get **Complete**: billing, booking, point of sale, access rules, an installable members' app, reports, attendance analytics, a year-end forecast and member health. Every feature has an optional agent built on the umbrella's AI foundation.

The approach, from [research.md](research.md):

- **Switches** (R2): the plan sets what the organisation may use. The owner switches each Gym feature on for all locations or chosen ones, and Insights features for the whole organisation. One `FeatureFlagService` resolves both layers per location. Today's fail-closed gate filters stay in place, and a `FeatureGuard` adds the per-location check.
- **Money** (R3): the gym's own ledger and billing schedule, with processors behind a `PaymentProcessor` port. Stripe is the only adapter now (card, wallets, SEPA, Bacs and ACH debits, Terminal readers). A second processor later is a new adapter, and no feature changes.
- **Figures** (R4): fixed, versioned metric definitions over per-location daily rollups in the tenant's own database. The dashboard, reports, analytics, forecast and member health all use them. AI never produces a figure.
- **Agents** (R5): each operation gets an `x-ai-tool` marking as it's built. Agents per feature use the cheapest model that passes the test set. Reporting questions become a validated query plan over the metric catalogue.
- **Delivery** (R1): fourteen slices, S0 to S13. Essentials is complete at S5, Billing comes at S6, and agents at S13. Sign-up stays closed to outside gyms until all fourteen meet the success criteria (FR-095).

## Technical Context

**Language/Version**: Java 25 (API) · TypeScript 5.x / React 19 (SPA)

**Primary Dependencies**: Spring Boot 4.2, Spring Security (staff issuer, athlete issuer; ADR-0023, ADR-0024), Spring Data MongoDB, Spring Modulith events with the Mongo outbox (ADR-0017), ShedLock (once-only sweeps, spec 008 practice), stripe-java (Payment Element mandates, off-session PaymentIntents, Terminal server-driven), OpenTelemetry, Micrometer. New: a Web Push library for VAPID (chosen in S8; `nl.martijndwars:web-push` or an equivalent maintained library). SPA: Vite, Zod, a service worker built with Vite's PWA tooling (chosen in S8), the existing chart approach per the dataviz rules

**Storage**: MongoDB replica set, one database per organisation (ADR-0022). Collections in [data-model.md](data-model.md); each gets a `specs/database-contracts/` file in its slice

**Testing**: JUnit + Testcontainers (API) · Vitest with MSW (SPA) · Playwright in `bjjeire-tests` (`gym.md`, `insights.md`) · AI safety tests gate PRs, quality tests nightly and advisory

**Target Platform**: AKS via Flux (`bjjeire-gitops`, `bjjeire-deploy`) · local docker compose. Phones through the installable web app

**Project Type**: Modular monolith (tenant API + SPA in this repo). No new deployable. Entitlements come from configuration until the control plane exists

**Performance Goals**: dashboard under 3 s for 20,000 members and 200 locations (SC-005); check-in under 5 s and a two-item sale under 30 s (SC-004); switch changes visible within 1 minute (FR-008)

**Constraints**: OpenAPI/Pact gates (all changes additive); path-filtered CI; light and dark themes (ADR-0031); one image digest for every organisation (ADR-0004, ADR-0026); no secret in `/config.json`; only the Stripe adapter imports Stripe (FR-018); AI cost under 10% of plan price (SC-009); under-18s and opted-out members never scored (FR-086, FR-086a)

**Scale/Scope**: up to 50 organisations in year one, the largest with 200 locations, 20,000 members and about 3 million attendance records a year (umbrella SC-008); 14 features, 14 slices, about 130 requirement scenarios (`#9200`–`#9339`)

No NEEDS CLARIFICATION remains. The business defaults left for slice planning are in [research.md § Deferred](research.md#deferred).

## Constitution Check

*GATE: Must pass before research. Re-checked after design.*

Constitution 1.5.0, with the umbrella's 1.6.0 (principle VI, "AI acts as the user") still to merge before S13.

- [x] **I. Spec → Contract → Tests → Code → Cloud**: the spec is clarified; contracts are in [contracts/](contracts/); each slice starts with failing tests at its owning tier (research R14); each new collection gets its database contract in its slice
- [x] **II. Package-by-feature (ADR-0001)**: new flat tenant packages (below), each with its controller, service, DTOs, domain and repository. No cross-tenant data. Shared code only where two features share it: the `FeatureGuard` in `web`, and new permissions in `common/StaffPermission`
- [x] **III. Contracts are artifacts (ADR-0002)**: every change is additive. New flag keys and routes go into the published OpenAPI; the SPA types and the `bjjeire-tests` Zod schemas follow in the same slice
- [x] **IV. Test-first at the owning tier**: T1 for rules (switch resolution, readiness, health, forecast, tax), T2 for the route, role, location and flag matrix and the billing run, T3/T4 for the kiosk queue and member app, and T6 for the listed issues
- [x] **V. Public reads, authenticated writes, fail-closed flags**: new flags fail closed. Writes are staff (role table), athlete (own records and those they pay for), the kiosk device token (check-in only), or the platform's internal route (processor events re-read by id). Public writes are limited to join and trial, which are rate-limited. **Amendment needed**: principle V names the kinds of write and the flags, so the kiosk device token, the public join and trial writes, and per-location switches need constitution 1.7.0 with ADR-0032
- [x] **No new CI job left out of the aggregator (ADR-0003)**: none planned. The FR-018 architecture test runs inside `java_api`
- [x] **Themes and copy (ADR-0031, ADR-0008)**: new pages use content files and test-id constants; charts follow the dataviz rules in both themes; the ux-ui-agent-skills gates run on each UI slice
- [x] **Cloud**: AKS, Flux and Mongo only. New secrets (VAPID private key, kiosk token key, rotating-code key) come through External Secrets from Key Vault, with terraform and gitops edits made from here and never applied
- [x] **Images by digest and runtime config (ADR-0004, ADR-0026)**: one web image. The manifest is rendered from `/config.json` keys at start-up

**Post-design re-check**: passes, given the decisions below are merged before the slices that need them.

## Decisions to record (before building)

| ADR | Decision | Needed before | Extends / amends |
|---|---|---|---|
| 0032 | Per-organisation feature switches: plan entitlement plus an owner setting per location; per-location gate; presets; read-only after a downgrade | S1 | Constitution V; umbrella R11 |
| 0033 | Gym billing owns its schedule and ledger; processors behind a port; Stripe first (card, wallets, bank debits, Terminal) | S6 | ADR-0013, ADR-0025; umbrella R7 (memberships no longer on Stripe Billing) |
| 0034 | Insights are fixed rules over per-tenant rollups; one metric catalogue; AI never produces a figure | S5 | Umbrella R17 (member risk) |

Numbers 0029 and 0030 stay reserved for the umbrella's AI foundation and AI tests. Each new ADR gets a row in the `AGENTS.md` table and a line in `docs/adr/README.md`. **Constitution amendment 1.7.0** (with ADR-0032) adds to principle V: the kiosk device token as a fourth kind of caller, the public join and trial writes, and per-location fail-closed flags. To principle II it adds the new packages. Migration line: "flags are now per organisation and per location; a feature flag's check is the `FeatureFlagService`, never the environment."

## Delivery

The slices are in [research.md § R1](research.md#r1-delivery-in-slices). Gates:

- **S0** merges the records first. **S1** before everything else.
- **S2 → S3 → S4 → S5** is Essentials. After S5, BJJ Éire and internal test organisations can use the Gym module.
- **S6** (Billing) can start in parallel with S3 once S2 has merged.
- **S7–S12** follow their "Needs" column. S10 builds the metric catalogue that S11 and S12 read.
- **S13** waits for the umbrella's AI foundation and ADR-0029/0030.
- **Launch gate** (FR-095): S0–S13 done, and SC-001 to SC-011 verified.

## Project Structure

### Documentation (this feature)

```text
specs/010-gym-management-insights/
├── spec.md
├── plan.md              # this file
├── research.md          # R1–R14
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── api-changes.md
│   └── spa-and-config.md
├── checklists/requirements.md
└── tasks.md             # /speckit-tasks
```

Living specs created as slices ship: `specs/features/gym.md` and `specs/features/insights.md` with `specs/stc/gym/` and `specs/stc/insights/`. `specs/features/platform.md` gets the features page (S1), and `specs/features/admin.md` the dashboard move (S5).

### Source Code

```text
src/bjjeire-api/src/main/java/com/bjjeire/api/
├── web/                 # FeatureFlag gains 13 flags; FeatureFlagService reads entitlement + featureSettings; FeatureGuard; gate filters per feature (S1)
├── feature/             # NEW: featureSettings, presets, off-impact, features page API (S1)
├── member/              # NEW: members, payers, families, waiver, opt-out (S2)
├── membership/          # NEW: plans, memberships, freeze/change/cancel, join flow (S2, S6)
├── timetable/           # NEW: classes, sessions, session sweep (S2)
├── attendance/          # NEW: check-in, kiosk pairing and sync, roll call, codes (S3)
├── access/              # NEW: access windows, access events, log (S3)
├── belt/                # NEW: belt systems, requirements, curriculum, readiness, promotions (S4)
├── dashboard/           # NEW: today screen (S5)
├── billing/             # NEW: ledger, schedule, billing run, PaymentProcessor port, StripeProcessor adapter (S6)
├── booking/             # NEW: bookings, waitlist, rules, private slots, trials (S7)
├── memberapp/           # NEW: push subscriptions, notification sender (S8)
├── pos/                 # NEW: sales, readers, till days, items (S9)
├── metrics/             # NEW: metric catalogue, rollups, rebuild sweep (S10; dashboard's first metrics in S5)
├── report/              # NEW: reports, drill-down, export, schedules (S10)
├── attendanceanalytics/ # NEW (S10)
├── forecast/            # NEW (S11)
├── memberhealth/        # NEW: health labels, nightly sweep (S12)
├── product/             # listens for StockSold from pos (S9)
├── organisation/        # financial year end setting; location close checks new features (S6)
└── common/              # StaffPermission gains the 010 permissions

src/bjjeire-app/
├── public/              # manifest rendered at start-up (S8)
└── src/
    ├── features/feature-flags/   # new keys, per-location hook (S1)
    ├── features/features-admin/  # NEW (S1)
    ├── features/gym/             # NEW: members, plans, timetable, attendance, belts, billing, booking (S2–S7)
    ├── features/kiosk/           # NEW: offline check-in (S3)
    ├── features/member-app/      # NEW: /m pages, push, service worker (S8)
    ├── features/pos/             # NEW (S9)
    ├── features/insights/        # NEW: dashboard, reports, analytics, forecast, member insights (S5, S10–S12)
    ├── config/content/           # gym.ts, insights.ts, kiosk.ts, memberApp.ts
    └── constants/                # gymDataTestIds.ts, insightsDataTestIds.ts, kioskDataTestIds.ts

seeder/data/              # members, plans, timetable, belt systems, 12 months of attendance and billing for the test dataset

# sibling repos (edited from here, never applied)
bjjeire-gitops            # BJJPLATFORM_ENTITLEMENTS per tenant; ExternalSecrets for VAPID and kiosk keys
bjjeire-deploy            # chart env for entitlements and the new secrets
bjjeire-terraform-azurerm-aks  # Key Vault secrets for VAPID, kiosk and rotating-code keys
bjjeire-tests             # specs/features/gym.md, insights.md; page objects for /admin/dashboard move
```

**Structure Decision**: follow the existing feature slices. Seventeen new flat feature packages in the tenant API, mirrored by feature folders in the SPA. No new top-level layout and no new deployable.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Our own billing schedule and ledger instead of Stripe Billing subscriptions | The owner asked for a design that can add other processors later (clarification Q2). Forecasting must read the real schedule, and manual payments must share one model with card payments | Stripe Billing puts schedules and invoices in Stripe, so a second processor would need a second billing model, and forecasting would depend on Stripe's records. Mitigation: retries, SCA links and proration are kept to the small set the spec asks for, and covered by T2 tests against Stripe's test mode |
| Entitlements read from configuration, not the control plane | The control plane isn't built yet | Building it first would hold up every gym feature. The control plane later writes the same input, so the change is limited to where the value comes from |
| Seventeen new packages in one record | Each feature has its own switch, so each needs its own boundary (package-by-feature) | Merging features into fewer packages would blur the per-feature gates and the FR-018 dependency rule |
