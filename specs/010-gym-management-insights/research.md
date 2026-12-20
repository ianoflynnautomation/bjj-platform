# Research: Gym Management and Insights

Each entry gives the decision, the rationale and the alternatives considered. Every NEEDS CLARIFICATION in the plan's Technical Context is resolved here. Entries cite the umbrella research ([specs/005-bjj-gym-platform/research.md](../005-bjj-gym-platform/research.md)) where they build on it.

---

## R1. Delivery in slices

- **Decision**: fourteen slices, each its own pull request and each leaving `main` releasable. A slice ships behind its feature's flag, so an unfinished module is invisible.

| Slice | Content | Spec | Needs |
|---|---|---|---|
| S0 | Records: ADR-0032 to ADR-0034, constitution amendment 1.7.0, `specs/stc/gym/` and `specs/stc/insights/`, database contracts | — | Nothing |
| S1 | Feature switches: entitlements, owner settings per location, presets, the features page, gate per location | Story 1, FR-001 to FR-009 | S0 |
| S2 | Members, plans, families, manual payments, timetable and sessions | Story 2 (`#9210`), FR-010, FR-011, FR-013 | S1 |
| S3 | Attendance, check-in points, the offline kiosk, access rules and log | Stories 3 and 7, FR-020 to FR-023, FR-060 to FR-063 | S2 |
| S4 | Belt tracking | Story 4, FR-030 to FR-035 | S3 (readiness reads attendance) |
| S5 | Dashboard (Essentials complete) | Story 9, FR-080, FR-081, FR-089 | S3, S4 |
| S6 | Billing: the money ledger, the Stripe adapter, recurring charges, family payers, discounts, tax, past due | Story 2 (`#9211`–`#9215`), FR-012 to FR-018 | S2 |
| S7 | Booking: capacity, waitlist, cancellation rules, private lessons, trials | Story 5, FR-040 to FR-045 | S2; payments for private lessons need S6 |
| S8 | Members' app: installable web app, offline shell, push with email fallback | Story 8, FR-070 to FR-074 | S3, S7 |
| S9 | Point of sale: sales, in-person readers, till day | Story 6, FR-050 to FR-054 | S6 |
| S10 | Metrics store, Reporting and Attendance analytics | Stories 10 and 11 (non-AI scenarios), FR-082, FR-083 | S3, S6 |
| S11 | Revenue forecasting | Story 12 (non-AI scenarios), FR-084, FR-085 | S6, S10 |
| S12 | Member insights | Story 13, FR-086, FR-086a, FR-087 | S3, S6, S10 |
| S13 | Agents per feature, the reporting question planner, AI usage per feature | Story 14, `#9292`, `#9302`, `#9313`, FR-090 to FR-094 | Umbrella AI foundation (sub-record "AI foundation and staff assistant") and ADR-0029/0030 |

- **Rationale**: Essentials (S1–S5) is usable on its own by a simple gym, and proves the switch model before Billing adds money. Billing (S6) is isolated so its risk does not block the rest. Agents come last because they depend on the umbrella's AI foundation, and every feature must work without AI anyway (FR-080, SC-010).
- **Launch** (FR-095): sign-up for outside gyms stays closed until S0–S13 meet SC-001 to SC-011. Slices may ship to BJJ Éire and internal test organisations earlier.
- **Alternatives considered**: one slice per user story in priority order (Booking before Belts and Dashboard): rejected, because it delays the first coherent product (Essentials). A big-bang module release: rejected, too large to review.

## R2. Feature switches: entitlement, owner setting, location

- **Decision**: two layers, both read by one `FeatureFlagService`:
  1. **Entitlement** — what the plan includes, for the whole organisation. It comes from the control plane. Until the control plane exists (umbrella sub-record "control plane and provisioning"), it is a tenant setting rendered from Helm values (`BJJPLATFORM_ENTITLEMENTS=Gym,Booking,…`), exactly as umbrella R11 renders module flags. The control plane later writes the same input.
  2. **Owner setting** — a `featureSettings` document per feature in the tenant database: `off`, `allLocations`, or `chosenLocations` with a list of location ids (Gym features only; Insights features are `off` or `on`). Written only by owners (FR-006), each change audited.
  - A feature is on at a location when it is entitled, the owner setting covers that location, and every feature it needs is on there too (FR-004). Dependencies are a fixed table in code, next to the `FeatureFlag` enum.
  - `FeatureFlagContext` gains an optional `locationId`. `isEnabled(flag, context)` answers for that location; without one it answers "on anywhere".
  - **Gating**: a feature off everywhere answers 404 for all its routes, ahead of authentication, as the `FeatureGateFilter` family does today. A feature on at some locations passes the filter; each service then checks the location of the record or request through a `FeatureGuard` (the same shape as `LocationGuard`) and answers 404 for a location where it is off.
  - **Propagation within one minute (FR-008)**: settings are cached per pod for 30 seconds and evicted on a `FeatureSettingChanged` application event (ADR-0017 outbox), so the pod that took the write updates at once and others within 30 seconds. The SPA re-fetches flags on focus and every 60 seconds.
  - **Wire**: `GET /api/v1/featureflag` keeps its flat `{ "Competitions": true, … }` shape (on anywhere), and adds new keys for each new feature. A new `GET /api/v1/featureflag/locations` returns `{ locationId: { flag: bool } }` for the SPA and app. Additive, no break.
  - **Turning off with live obligations (FR-007)**: each feature contributes a `FeatureOffImpact` (autopay members, future bookings, access rules), shown on the confirm dialog. Switching off never deletes.
  - **Downgrade**: when an entitlement is withdrawn with data present, the feature goes read-only for 30 days (writes refused with a clear problem type), then hidden. Data kept.
- **Rationale**: keeps constitution V's fail-closed flags and today's filter design. Location scoping reuses spec 007's location model. The cache rule meets FR-008 without a new message bus.
- **Alternatives considered**: an external flag service (Unleash, LaunchDarkly, Azure App Configuration): a new paid dependency per tenant and a second source of truth next to the plan; rejected. Entitlements only from env (redeploy per owner toggle): 3-minute Flux round trip and an owner action that needs a deploy; rejected. Per-location flags in the plan: plans are sold per organisation (clarification 2026-12-13).
- **ADR**: ADR-0032 — "Per-organisation feature switches: plan entitlement plus owner setting per location". Extends constitution V and umbrella R11.

## R3. Payments: our own ledger, processors behind a port

- **Decision**:
  - The tenant keeps its **own money ledger** in a new `billing` package: `Invoice`, `Payment`, `Refund`, `Discount`, `PaymentMethodRef`, `BillingSchedule`. Every feature (memberships, booking, point of sale, reports, forecasts) reads and writes money only through it (FR-018).
  - Processors sit behind a `PaymentProcessor` port: `createCustomer`, `setupPaymentMethod` (returns a client secret for the SPA), `chargeOffSession(invoice, method)`, `startInPersonPayment(sale, reader)`, `refund`, and `interpret(event) → LedgerEvent`. One adapter now: `StripeProcessor`, on the location's or organisation's connected account (ADR-0025).
  - **Schedules are ours, not Stripe Billing's.** A once-only daily billing run (ShedLock, spec 008 practice) raises due invoices and charges saved payment methods off-session, with the application fee per charge (ADR-0025). Retries follow the owner's schedule (default: day 1, 3, 5, 7); then past due.
  - **Methods** (clarification Q2): card, Apple Pay and Google Pay through the Payment Element; SEPA Direct Debit, Bacs Direct Debit and ACH Direct Debit as saved mandates; Stripe Terminal readers for point of sale. Each location turns methods on from those its country supports.
  - **Confirmation**: only a processor event re-read by id confirms a payment (ADR-0013, ADR-0025). Bank debits are `pending` until the processor says `succeeded` (days later); access follows the owner's policy for pending.
  - **SCA**: an off-session charge that needs authentication sends the payer a link to the hosted confirmation page and counts as a failed attempt until done.
  - **Tax**: each location sets whether prices include tax and the rate per item kind; invoices show it. No filing.
  - **Billing off**: manual payments are written to the same ledger with `method = cash|bankTransfer|other` and `processor = none`, so reports and forecasts are the same with Billing on or off.
- **Rationale**: Owning the schedule and ledger is what makes processor C possible later. A second adapter implements the port, and no feature changes (FR-018). It also gives forecasting the real schedule (FR-084), keeps family payers and manual payments in one model, and charges the application fee the same way as competitions and merch.
- **Cost of the choice**: we build retries, proration and dunning that Stripe Billing would give. Proration is limited to whole-period changes plus an owner-allowed prorated credit; mid-period plan maths stays simple.
- **Alternatives considered**: Stripe Billing subscriptions on the connected account (umbrella R7's original plan): best Stripe-native dunning, but schedules and invoices live in Stripe, so a second processor would need a second billing model and forecasting would read Stripe's records; rejected for extensibility. A payment-orchestration vendor (e.g. a multi-processor gateway): a new paid dependency and data processor; rejected for now.
- **ADR**: ADR-0033 — "Gym billing owns its schedule and ledger; processors behind a port; Stripe first". Amends umbrella R7 for memberships (competitions and merch keep their Checkout flows).

## R4. Insights: fixed rules over a metrics store, no warehouse

- **Decision**:
  - A `metrics` package keeps **daily rollups** per location: attendance per session and hour, active members by plan, joins, cancellations, freezes, revenue by plan, item and method, refunds, failed payments. Rollups are updated by listeners on domain events (attendance recorded, membership changed, payment succeeded) and rebuilt for the last 3 days by a nightly once-only sweep, so a missed event heals itself.
  - **Dashboard** reads today's live counts (small, indexed queries) plus rollups for the period comparisons.
  - **Reports** read rollups for figures and the source collections for drill-down lists (FR-081). The count in the figure and the list come from the same query definition, so they match.
  - **Metric catalogue**: every reportable figure is a named, versioned definition (`activeMembers`, `churnRate`, `retentionByJoinMonth`, `avgFill`, …) with its dimensions (period, location, plan, item, method, class, coach). Reports, the dashboard and the reporting agent (R5) all use the catalogue. A figure is never computed anywhere else (FR-088).
  - **Forecast** (FR-084): per location, project each active membership forward month by month to the financial year end using its own schedule, multiplied by the probability it survives (the organisation's own monthly cancellation rate by plan and tenure band, last 12 months). Add expected joiners (last 12 months' average by month, seasonally weighted when 24 months exist). Class packs and drop-ins use their monthly averages. Range: the 10th and 90th percentile of 1,000 bootstrap resamples of the monthly rates. Under 3 months of history: renewals only, flagged uncertain (`#9311`). What-ifs adjust the inputs and rerun; nothing is saved to billing.
  - **Member health** (FR-086): extends umbrella R17's statistical score. Inputs: attendance in the last 4 weeks against the member's own 12-week baseline, missed bookings, failed payments, freezes, weeks since last promotion against the organisation's median. Rules give **drifting** (attendance under 50% of baseline, or two or more risk signals), **thriving** (at or above baseline for 8 weeks, plus one positive signal: promotion-ready, a streak, or a long tenure) and **steady** otherwise. Nightly, under 18s and opted-out members excluded before scoring. Each label keeps its reasons.
- **Rationale**: SC-005 (3 seconds for 20,000 members and 200 locations) needs precomputed rollups, but a warehouse per tenant would break SC-009's cost line and ADR-0022's one-database isolation. Fixed rules make every figure repeatable and free per use (FR-093).
- **Alternatives considered**: a shared analytics warehouse across tenants: cross-tenant data, against ADR-0021/0022; rejected. Mongo time-series collections: considered for attendance, but rollups by day and hour are small enough as ordinary documents and keep one backup model; may revisit if attendance volume grows. ML forecasting: opaque, needs more history than most gyms have; rejected.
- **ADR**: ADR-0034 — "Insights are fixed rules over per-tenant rollups; AI never produces a figure".

## R5. Agents: tools on the umbrella AI foundation, cheapest model that works

- **Decision**:
  - This record builds **no AI plumbing**. Agents use the umbrella foundation (R17): tools from `x-ai-tool` OpenAPI markings, the caller's own token, proposals with an `X-Confirmation` token, the MCP endpoint, metering and the AI audit.
  - Each new operation in this record gets its `x-ai-tool` marking as it is built (S2–S12), so the MCP endpoint and agents gain the action with no extra work (FR-092). Writes are `confirm: true`.
  - **Per-feature agent**: a short system prompt per feature, its own subset of tools, and its own switch (FR-009). An agent never sees tools of a feature that is off at the person's locations.
  - **Reporting questions** (`#9292`): the model turns the question into a **query plan** over the metric catalogue (R4): metric names, dimensions, period, locations. Code validates the plan, runs it, and returns the figures. The model then writes one or two sentences around figures it did not compute. A question the catalogue cannot answer is answered "I can't work that out yet", never estimated.
  - **Model use**: Haiku 5.5 for message drafts, explanations and query plans; Sonnet 5.5 only where Haiku's score on the AI test set falls short (decided per feature in S13). Prompt caching for system prompts and tool lists.
  - **Cost guard**: the per-organisation allowance (umbrella FR-079) is split per feature in the usage view. SC-009 is checked by the nightly AI test run, which records tokens per scenario. If a feature's cost per use pushes the plan above the 10% line, its default model or its prompt is reduced before launch.
  - **What stays deterministic**: counts, eligibility, readiness, waitlist moves, scheduling, billing, health labels, forecasts (FR-093).
- **Rationale**: Owner request: agentic, but at a price gyms can afford. Most of the value is in language (questions, drafts, explanations), which small models do cheaply. Figures from code cannot be hallucinated.
- **Alternatives considered**: free-form database queries written by the model: unsafe (cross-location reads) and non-repeatable; rejected. One general assistant only: loses per-feature switches and cost tracking; rejected.

## R6. Members' app: an installable web app

- **Decision**: the existing SPA becomes installable for members: a web app manifest generated per organisation from `/config.json` (name, short name, icons from the logo, theme colour; ADR-0026), a service worker that caches the app shell and the member's timetable, bookings and membership for offline reading, and a `/m` route set designed for phones. The service worker is hand-rolled (`public/member-sw.js`, with the cached paths listed in `features/member-app/sw-policy.ts`) rather than Vite PWA tooling, so the cache list stays one source a unit test can read. Fetch asks the network first and uses the cache only when the phone is offline. The cache name is versioned, and activate drops any older member-app cache, so a new release is not stuck on the previous shell. It does not cache check-in codes or any path that contains `/admin`.
  - **Push**: Web Push with VAPID keys per tenant (secret in Key Vault through External Secrets; public key in `/config.json`). Subscriptions stored per member device. On phones that can't take web push (older iOS, or not installed to the home screen), notifications fall back to email, and the app says so (spec edge case).
  - **Sign-in**: the platform athlete identity (ADR-0023); the organisation is the site the app was installed from. A member of two organisations installs each, or switches from the profile menu (`#9271`).
  - **Check-in code**: the app shows a signed QR that changes every 30 seconds (an HMAC of member id and time window with a tenant key), so a screenshot can't be shared. Members without the app get a static printable code that staff can revoke.
- **Rationale**: Clarification Q1. One codebase, released with every image.
- **Alternatives considered**: Capacitor wrapper or React Native: out of scope (Q1).

## R7. Check-in points and the offline kiosk

- **Decision**:
  - A **kiosk** is a staff-paired device: an owner or manager signs in on the tablet and pairs it to a location; it receives a long-lived, revocable device token limited to `CHECK_IN_KIOSK` (check in, look up today's sessions). It can't read member lists beyond the name shown on a successful check-in.
  - Offline: check-ins go to an IndexedDB queue, each with a client `opId` (UUIDv7). On reconnect the queue is posted; the API is idempotent by `opId` and by (member, session) (FR-020, FR-023). The kiosk caches today's sessions and a list of valid member codes with each member's access window, refreshed every 5 minutes while online. Offline refusals use the cached rules; staff can override.
  - This follows the umbrella's offline competition-day design (R9): an operation log idempotent by id. That design's ADR is still to be written (the umbrella's "0028" number went to the infrastructure rename). ADR-0032's text references R9 until it exists.
  - **Access rules** (Story 7): a plan carries access windows (weekday and time ranges per location, or "any time the location is open"). Every check-in attempt writes an `AccessEvent` (allowed, refused with reason, overridden by whom). An owner setting chooses whether entries outside a class count as attendance (FR-062).
- **Alternatives considered**: kiosk signed in as a staff member: leaks staff rights to an unattended tablet; rejected.

## R8. Booking

- **Decision**: a session's places are a counter on the session document, taken with a conditional update (`booked < capacity`), so two members can't take the last place. Waitlist entries are ordered by time; a cancellation publishes `PlaceFreed`, and a listener moves the first waiting person in if before the owner's cut-off (default 2 hours), and tells them. Late cancellation and no-show rules (none, count a class-pack credit, or a fee raised as an invoice through billing) are owner settings shown at booking. Private lessons are coach availability blocks split into slots; trials are bookings with a `prospect` (name, email) and no member, converted on joining.
- **Alternatives considered**: a distributed lock per session: unneeded given Mongo's atomic conditional update.

## R9. Belt systems and requirements

- **Decision**: belt systems belong to the organisation (clarification 2026-12-13); a location lists the systems it uses. Two systems seeded on organisation creation: Adult (white, blue, purple, brown, black; 4 stripes; black belt degrees out of scope) and Kids (the IBJJF children's colours with white bars, 4 stripes). Requirements per step (stripe or belt): minimum classes since the last promotion, minimum time at rank, minimum age, and curriculum items signed off by a coach. Readiness is computed by code when attendance or sign-offs change, and stored with what was met. Promotions are immutable records; a correction is a new record that supersedes. One rank per member per system across the organisation (FR-035).
- **Alternatives considered**: per-location systems (option B in clarification): rejected by the owner.

## R10. Members, families and identity

- **Decision**: a `Member` is the organisation's record of a person who trains. It may link to a platform athlete identity (when the member signs in) or not (added by staff, children). A `Payer` is either a member or a non-training adult; it links to the members it pays for. A child member has no sign-in; the payer acts for them. Members are unique per organisation by email when present, else by name with date of birth; imports flag clashes (umbrella FR-073).
- **Personal data**: who sees what follows spec 007's FR-001b. Coaches and front desk see names, ranks and attendance, not contact details beyond what a check-in shows.

## R11. Point of sale

- **Decision**: Stripe Terminal **server-driven** integration with internet-connected readers (no reader SDK in the browser). The SPA's till page starts a sale; the API creates the PaymentIntent on the connected account and hands it to the paired reader; the reader result arrives as a processor event re-read by id. Cash sales are written straight to the ledger. Merch items publish `StockSold`, which the `product` package applies to the location's stock (ADR-0016's stock rules), and the sale appears in shop orders as a `pos` channel order. A till day is opened and closed by a manager, with a counted cash figure.
- **Alternatives considered**: Bluetooth readers through the Terminal JS SDK: browser support is weaker; rejected. Tap to Pay on phones: needs a native app (Q1); later.

## R12. Reports export and schedules

- **Decision**: exports are CSV (UTF-8 with BOM so spreadsheet apps open it correctly), generated on request for the person's scope. A schedule stores the report definition, recipients (staff only, each with their own scope applied at send time) and a weekly or monthly day; a once-only sweep sends them by the existing `Mailer`. XLSX is not built.

## R13. Scale and performance

- **Decision**: indexes on attendance `(locationId, sessionDate)`, `(memberId, sessionDate)`; sessions `(locationId, startsAt)`; invoices `(status, dueOn)`, `(payerId, issuedOn)`; rollups `(locationId, day, metric)`. The largest planned organisation (20,000 members, 200 locations, about 3 million attendance records a year) stays within one database on the regional replica set (ADR-0022). The dashboard reads at most 30 days of rollups; reports over a year read monthly rollups, compacted nightly from daily ones older than 90 days.

## R14. Tests

- **Decision**: per the testing strategy's Agent entry:
  - **T1**: switch resolution and dependencies, readiness rules, health labels, forecast maths (seeded rates with fixed bootstrap seed), waitlist ordering, under-18 exclusion, tax maths.
  - **T2**: every route's role, location and flag refusal (generated matrix, as spec 007 did); billing run against Stripe test mode in a recorded-HTTP double; idempotent check-in and sync; rollup rebuild equals listener totals; report figure equals drill-down count.
  - **T3/T4**: features page, kiosk offline queue, the member app's install and push fallback, dashboard empty and partial states.
  - **T6**: the issues listed in the spec's Acceptance Coverage, in `bjjeire-tests/specs/features/gym.md` and `insights.md`.
  - **AI**: safety tests gate PRs; quality tests are advisory nightly (umbrella ADR-0030 pattern).

## Deferred

Business rules left for slice planning, with defaults that hold until the owner changes them: payment retry schedule (day 1, 3, 5, 7); past-due policy default (refuse check-in after 7 days); waitlist cut-off (2 hours); read-only period after a downgrade (30 days); trial limit (1 per person per location).
