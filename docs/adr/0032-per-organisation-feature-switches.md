# ADR-0032: Switch each feature per organisation and per location: plan entitlement plus an owner setting

- **Status:** Proposed
- **Date:** 2026-12-13
- **Applies to:** `web/FeatureFlag`, `web/FeatureFlagService` and `FeatureFlagServiceImpl`, `web/FeatureFlagContext`, the gate filters in `web/` and their order in `config/SecurityConfig`, the new `web/FeatureGuard`, the new `feature` package (`featureSettings`), `GET /api/v1/featureflag`, `GET /api/v1/featureflag/locations`, `/api/v1/feature/admin/**`, `bjjplatform.entitlements` (`BJJPLATFORM_ENTITLEMENTS`), the SPA's `features/feature-flags/` and `features/features-admin/`
- **Extends:** constitution principle V (fail-closed flags), umbrella research R11 ([specs/005-bjj-gym-platform/research.md](../../specs/005-bjj-gym-platform/research.md)). Design record: [specs/010-gym-management-insights/](../../specs/010-gym-management-insights/spec.md), research R2

## Context

Today a feature flag is a deployment setting. `FeatureFlagServiceImpl` reads
`Competitions` and `Merch` from configuration, and the umbrella's R11 renders
them per tenant from Helm values. Changing a flag takes a Flux round trip of
about three minutes, and only an operator can do it.

Spec 010 adds fourteen features in two modules, Gym and Insights, and the owner
asked for every one to be a switch: a small gym applies a simple set, a chain
applies everything. Three things don't fit a deployment flag:

- The plan decides what the organisation **may** use, but the owner decides
  what it **does** use, and changes that from the admin area without a deploy
  (FR-006, SC-002: visible within one minute).
- A chain switches Gym features on at some of its locations only (FR-002a,
  clarification 2026-12-13). Spec 007's locations exist; flags know nothing of
  them.
- Some features need others (Revenue forecasting needs Billing), and switching
  one off with live data (autopay, future bookings) must say what stops
  (FR-004, FR-007).

## Decision

A feature is on at a location when **all three** hold:

1. **Entitlement.** The organisation's plan includes it. Until the control plane
   exists (ADR-0021), the entitlement is the tenant setting
   `bjjplatform.entitlements`, rendered from `BJJPLATFORM_ENTITLEMENTS` in the
   chart values, as R11 renders module flags today. The control plane later
   writes the same input. Entitlement is per organisation, never per location.
2. **Owner setting.** A `featureSettings` document per feature in the tenant
   database: scope `off`, `allLocations` or `chosenLocations` with location ids.
   Insights features take only `off` and `allLocations`. Only owners write it,
   and each change is audited (FR-006).
   **Members and plans, and Timetable, stay on with the Gym module** (FR-001,
   FR-002). The features page lists both, with what they need. They have no
   separate off: wherever `Gym` is on, both are on, including for Booking's
   dependency on Timetable (FR-004). Thirteen flags are stored: `Gym`,
   Attendance, Belt tracking, Billing, Booking, Point of sale, Facility access,
   the members' app, Dashboard, Reporting, Attendance analytics, Revenue
   forecasting and Member insights. An owner cannot set Members or Timetable
   to `off` while `Gym` is on.
3. **Dependencies.** Every feature it needs is on at that location. The
   dependency table is fixed in code beside the `FeatureFlag` enum.

`FeatureFlagService` is the only place that answers. `FeatureFlagContext`
gains an optional `locationId`. With it, `isEnabled` answers for that location;
without it, it answers "on at any location".

Gating keeps today's design and adds one check:

- A feature that is off everywhere answers **404 for every route in its
  family, ahead of authentication**, through a gate filter like the existing
  ones. This is today's fail-closed rule.
- A feature that is on somewhere passes the filter. The service then checks
  the record's or request's location through `FeatureGuard`, which is shaped
  like `LocationGuard`, and answers 404 where the feature is off.

Settings are cached per pod for 30 seconds and evicted by a
`FeatureSettingChanged` application event through the outbox (ADR-0017). The
pod that took the write sees the change at once, and the others within 30
seconds. The SPA refetches flags on focus and every 60 seconds.

The wire stays additive (ADR-0002). `GET /api/v1/featureflag` keeps its flat
`{ "<Flag>": bool }` shape, meaning "on at any location", and gains a key per
new feature. `GET /api/v1/featureflag/locations` answers per open location.

**Presets** are named sets applied in one step: Essentials and Complete. A dry
run returns the change list before anything is written. Each feature can
contribute a `FeatureOffImpact` (members on autopay, future bookings, access
rules). Switching off shows it and needs confirmation. **Switching off never
deletes data**, and switching on again brings it back.

**Downgrade.** When an entitlement is withdrawn while the feature holds data,
the feature becomes read-only for 30 days, so the owner can export. Writes are
refused with a problem type. After that it is off. The data is kept until the
organisation closes.

## Consequences

- An owner changes what the gym uses in seconds, without an operator or a
  deploy. Plans can be sold as entitlements and the product stays one image for
  every organisation (ADR-0004, ADR-0026).
- Every new feature in spec 010 must:
  - add its flag with a wire name,
  - add a gate filter for its route family,
  - call `FeatureGuard` for every location-bound read and write,
  - and contribute a `FeatureOffImpact` if it holds live obligations.
  A feature that skips `FeatureGuard` leaks: it serves records at locations
  where the owner switched it off. The FR-003 IT, generated over the gate
  filters, and the per-location IT exist to catch that.
- **Breaks if reversed.** Reading a gym feature's flag from the environment
  instead of the `FeatureFlagService` ignores the owner's setting. The admin
  page then says "off" while the API still serves the routes. Removing the gate
  filter "because the guard checks anyway" exposes the route family to
  unauthenticated probing while the feature is off, against principle V.
- Up to 30 seconds of staleness on pods that didn't take the write. FR-008
  allows a minute.
- The existing `Competitions` and `Merch` flags keep their deployment source
  until the control plane moves every flag to entitlements. This ADR does not
  change them.

## Alternatives considered

- **An external flag service** (Unleash, LaunchDarkly, Azure App
  Configuration). This adds a paid dependency per tenant, and a second source of
  truth beside the plan. Rejected.
- **Entitlements and owner choices both in the environment.** Each owner toggle
  would need a deploy: a three-minute Flux round trip, and an operator in the
  loop. Rejected.
- **Per-location entitlement in the plan.** Plans are sold per organisation
  (clarification 2026-12-13). Rejected. Location scoping belongs to the owner's
  setting.
- **Becomes viable later:** when the control plane exists, it writes the
  entitlement input instead of Helm values. Nothing else in this decision
  changes.
