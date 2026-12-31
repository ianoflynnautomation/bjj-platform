# ADR-0025: Stripe Connect Standard with direct charges and an application fee; Connect events routed by the control plane, fetched by the tenant

- **Status:** Accepted (2026-12-04, #330); applied by spec 007 slice 6
- **Applied in spec 007 (2026-12-30):** direct charges, the fee rule (0% for now), metadata, refunds on the receiving account, and re-reading every event from Stripe (`#9120`–`#9125`, `#9051`). Two differences: accounts are created through Stripe's Accounts v2 API with an Account Link, not linked by OAuth ([research R10](../../specs/007-tenant-ready-app/research.md)); and until the control plane exists the tenant API hosts the Connect webhook (`/api/v1/stripe/connect-webhook`) and holds its secret.
- **Refunds and the fee (owner's decision, 2026-12-30):** a refund returns the platform fee in proportion to the amount refunded. Stripe keeps the fee with the platform unless `refund_application_fee` is set, and today's code does not set it. That changes nothing at 0%, but it must be built before a rate above 0% is set.
- **Date:** 2026-12-04
- **Applies to:** the tenant's `registration` and `order` payment code (`common.StripeMetadata`, the Checkout and refund calls, the `StripeEvent` dedupe store), a new tenant route `POST /internal/v1/stripe-events`, the control plane's `POST /platform/v1/stripe/connect-webhook` (ADR-0021); [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R7, FR-021. Extends [ADR-0013](0013-stripe-hosted-checkout-and-webhooks.md) and [ADR-0016](0016-bjjeire-merch-guest-checkout.md).

## Context

Today BJJ Éire has one Stripe account, with keys in the API's configuration, and
two signed webhooks: registration's (ADR-0013) and the shop's (ADR-0016). The
webhook is the only thing that confirms a payment.

On the platform, money goes to each gym, never through BJJ Éire (spec 005, Q3),
and the platform takes a fee on each payment. A chain can be paid centrally or
per location.

## Decision

- **Accounts.** One platform Stripe account, and Stripe Connect **Standard**
  connected accounts that the owner links by OAuth onboarding: one for the
  organisation (central mode) or one per location (per-location mode).
- **Charges.** **Direct charges** on the connected account, with
  `application_fee_amount` for competition sign-ups and merch, and
  `application_fee_percent` for membership subscriptions through Stripe Billing
  on the connected account. Payouts, refunds and disputes belong to the
  connected account. **Amended for gym memberships by
  [ADR-0033](0033-gym-billing-ledger-and-processor-port.md) (2026-12-13):** a
  membership is not a Stripe Billing subscription. The tenant owns the schedule
  and the ledger, and every gym charge carries `application_fee_amount`.
  Competitions, merch and the platform's own subscription are unchanged.
- **Events.** Connect webhooks arrive at one control-plane endpoint. The control
  plane checks the signature, looks up `event.account` → organisation and
  region, and forwards **the event id only**, once, with retries, to the
  tenant's `POST /internal/v1/stripe-events` (mesh mTLS plus a platform service
  token).
- **The tenant fetches the event from Stripe** (`GET /v1/events/{id}` with the
  `Stripe-Account` header) and processes it idempotently through the existing
  `StripeEvent` store. ADR-0013's rule stands: only a confirmed Stripe event
  confirms a payment, and the tenant never holds the webhook secret.
- **Metadata.** `bjjeireKind` (ADR-0016) is joined by `orgSlug` and
  `locationId` on every Checkout Session, PaymentIntent and Refund.
- **The platform's own subscription billing** uses Stripe Billing on the platform
  account, handled entirely in the control plane.

## Consequences

- BJJ Éire never holds a gym's money and is not merchant of record; each gym
  handles its own disputes in its own Stripe dashboard.
- The webhook secret stays in one place, the control plane. A forged forward
  can't confirm anything, because the tenant re-reads the event from Stripe.
- BJJ Éire itself becomes organisation #1 with its own connected account, so its
  competitions and merch move from the platform account to Connect (sub-record
  007).
- A webhook endpoint per tenant, or confirming from the forwarded body, would
  reintroduce a shared secret or a path to confirm a payment without Stripe.

## Alternatives considered

- **Express accounts.** The platform would carry more dispute liability.
- **Destination charges.** The platform becomes the merchant of record.
- **A Connect webhook endpoint per tenant.** Connect endpoints are platform-level,
  and every tenant would need the shared secret.
