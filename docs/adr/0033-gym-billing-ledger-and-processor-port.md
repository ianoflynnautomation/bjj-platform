# ADR-0033: Gym billing keeps its own schedule and ledger, with payment processors behind a port and Stripe first

- **Status:** Proposed
- **Date:** 2026-12-13
- **Applies to:** the new `billing` package (`Invoice`, `Payment`, `Refund`, `Discount`, `PaymentMethodRef`, `BillingSchedule`, the billing run, the `PaymentProcessor` port and its `StripeProcessor` adapter), every spec 010 feature that takes or reports money (`membership`, `booking`, `pos`, `metrics`, `report`, `forecast`), `POST /internal/v1/stripe-events` (new event kinds), the FR-018 architecture test in `java_api`
- **Amends:** umbrella research R7 ([specs/005-bjj-gym-platform/research.md](../../specs/005-bjj-gym-platform/research.md)) for memberships only. **Extends:** [ADR-0013](0013-stripe-hosted-checkout-and-webhooks.md), [ADR-0025](0025-stripe-connect-standard-direct-charges.md). Design record: [specs/010-gym-management-insights/](../../specs/010-gym-management-insights/spec.md), research R3

## Context

The umbrella's R7 planned membership subscriptions as Stripe Billing
subscriptions on the connected account, with `application_fee_percent`. Spec
010 changes what memberships must do:

- The owner wants Stripe only for now, but **other processors (Square, Adyen)
  must be addable later without changing how features behave** (clarification
  Q2, FR-018).
- Revenue forecasting projects each membership's real schedule to the
  financial year end (FR-084). Reports and forecasts must give the same figures
  with Billing on or off. With Billing off, payments are recorded by hand
  (`#9210`).
- Family payers, discounts, point-of-sale sales and private-lesson fees all
  write money, and must show in one billing history per member (`#9215`,
  `#9252`).
- Methods widen beyond one-off Checkout payments: card and wallets saved for
  later charges, SEPA, Bacs and ACH Direct Debit mandates, and Stripe Terminal
  readers at the desk.

With Stripe Billing, schedules and invoices live in Stripe. A second processor
would need a second billing model, and the forecast would read Stripe's
records instead of ours.

## Decision

The tenant keeps **its own money ledger and billing schedule** in a `billing`
package. Every feature reads and writes money only through it.

- **Records.** Invoices, payments, refunds and discounts live in the tenant
  database. Each is in one location's currency. A manual payment (Billing
  off) is a ledger record with `processor = none` and a method of cash, bank
  transfer or other. Reports and forecasts don't care which kind it is.
- **Port.** Processors sit behind `PaymentProcessor`:
  - `createCustomer`
  - `setupPaymentMethod`, which returns the processor's hosted page where the
    payer saves a method (for Stripe, a Checkout Session in `setup` mode)
  - `chargeOffSession(invoice, method)`
  - `startHostedPayment(invoice)`, the hosted page where a payer pays one
    invoice now (after the bank asks them to authenticate, or when past due)
  - `startInPersonPayment(sale, reader)`, added with the till (slice S8)
  - `refund`
  - `interpret(event) → LedgerEvent`

  `StripeProcessor` is the only adapter now. It charges on the location's or
  organisation's connected account, as direct charges with the application fee
  per charge (ADR-0025).
- **Only the adapter imports Stripe.** An architecture test in `java_api`
  fails if any class outside the adapter imports `com.stripe` for gym billing.
  Competitions and merch keep their existing Checkout code (ADR-0013,
  ADR-0016).
- **Schedules are ours.** A daily billing run raises due invoices and charges
  saved methods off-session. It runs once across pods (ShedLock, spec 008
  practice). Failed charges retry on the owner's schedule, by default on days
  1, 3, 5 and 7, and then the membership is past due. An off-session charge
  that needs authentication sends the payer a link to the hosted confirmation
  page. It counts as a failed attempt until done.
- **Only a processor event confirms.** A payment is confirmed only by a
  processor event re-read by id: for Stripe, fetched with `Stripe-Account`
  after the control plane forwards its id on `/internal/v1/stripe-events`
  (ADR-0013, ADR-0025). Bank debits stay `pending` until the processor reports
  them `succeeded`, which can take days. Access while pending follows the
  owner's policy.
- **Tax.** Each location sets whether prices include tax, and the rate per item
  kind. Invoices show it. Nothing is filed.

## Consequences

- A second processor is a second adapter. No membership, booking, point-of-sale,
  report or forecast code changes. That is the owner's Q2 requirement.
- The forecast reads real schedules from our own database. Billing on and off
  share one model, so dashboards, reports and forecasts don't fork.
- **Cost.** We build what Stripe Billing would give: retries, dunning and
  proration. Proration is kept small: whole-period changes, plus a prorated
  credit where the owner allows it. The billing run is covered by T2 tests
  against a recording double of the `PaymentProcessor` port, with T1 tests on
  the Stripe adapter's request parameters and event mapping. Nothing in CI
  calls Stripe.
- **Breaks if reversed.** If a feature calls `com.stripe` directly, for example
  to "just create a PaymentIntent" for a private lesson, the FR-018 test fails.
  If that test is weakened, the second processor needs edits in every feature
  that took the shortcut. If a payment is confirmed from a redirect, a client
  callback, or the forwarded event id without re-reading it, anyone who can
  reach the route can mark an invoice paid. That breaks ADR-0013's "the
  webhook is the only confirmer".
- Memberships no longer use `application_fee_percent` on subscriptions. Every
  gym charge carries `application_fee_amount`, computed per charge, as
  competitions and merch do.

## Amendment, 2026-12-18 (slice S6)

Payers save a method on Stripe's hosted Checkout in `setup` mode, not the
embedded Payment Element. The owner chose it while S6 was built: no Stripe
script, publishable key or connected-account id in the SPA, no CSP change,
and the same methods (card, Apple Pay and Google Pay, SEPA, Bacs, ACH). It
matches how competitions and merch already pay (ADR-0013). Returning from the
hosted page confirms nothing: the `setup_intent.succeeded` event, re-read by
id, saves the method, and only then is the first invoice charged. The embedded
element can replace the redirect later as an SPA-only change behind the same
port.

## Alternatives considered

- **The embedded Payment Element for saving a method** (this record's first
  draft). Payers stay on the page, but the SPA must load Stripe's script, carry
  the publishable key and the connected account in `/config.json` (ADR-0026),
  and open the CSP to Stripe's frames. Deferred in slice S6 for the hosted
  page above.

- **Stripe Billing subscriptions on the connected account** (umbrella R7 as
  written). This gives the best Stripe-native dunning. But schedules and
  invoices live in Stripe, so a second processor needs a second billing model,
  and the forecast reads Stripe. Rejected for extensibility.
- **A payment-orchestration vendor** (a multi-processor gateway). A new paid
  dependency and a new data processor for every tenant. Rejected for now.
- **Becomes viable later:** if an orchestration vendor becomes cheap and
  region-compliant, it fits as one more adapter behind the same port.
