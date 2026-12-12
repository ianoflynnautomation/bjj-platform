# Database contract: BJJ Éire competition registration

Named by [ADR-0015](../../docs/adr/0015-bjjeire-competitions-inside-competitions.md). The pre-rename collection is dropped at API startup, not migrated (`MongoIndexInitializer.dropLegacyCollections`).

**Collections**: `BjjEireCompetitionRegistration`, `StripeEvent`
**Java**: `com.bjjeire.api.registration.CompetitionRegistration` (embedded `Payment`, `Refund`, and `competitor.Academy`), `com.bjjeire.api.registration.StripeEvent`

The collection name stays `BjjEireCompetitionRegistration`, and this file keeps its name, for the same reason as the competition document: the directory's archived `Competition` collection (spec 006 T056) still occupies the unprefixed name. Spec 007 slice 1 renames the Java type; it does not rename the stored collection. A `divisionId` still points at a `BjjEireCompetition.divisions[].id`.
**Seeder**: none yet. Sign-ups are created only through `POST /api/v1/registration`; a test seed for results waits for slice 5.
**API contract**: [../stc/competitions/contract.yaml](../stc/competitions/contract.yaml), [../001-tournament-registration/contracts/stripe-webhook.md](../001-tournament-registration/contracts/stripe-webhook.md)
**Design record**: [../001-tournament-registration/data-model.md](../001-tournament-registration/data-model.md) § BjjEireCompetitionRegistration, research R4, R5, R8

One competitor's entry in one division. Public competitor lists, podiums and
rankings are built from the snapshot fields here, never from `Account`
(FR-011). No card data is stored (FR-023).

## BjjEireCompetitionRegistration

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | also the Stripe `client_reference_id` and `metadata.registrationId` |
| `competitionId` | `competitionId` | ObjectId string, stored as a string | |
| `locationId` | `locationId` | ObjectId string \| null | copied from the competition when the sign-up is created. The start-up move sets it on every row that lacks one. A sign-up does not choose its own location |
| `divisionId` | `divisionId` | ObjectId string, stored as a string | a `BjjEireCompetition.divisions[].id` |
| `accountId` | `accountId` | ObjectId string, stored as a string \| null | `Account._id`; unset when the account is deleted |
| `status` | `status` | enum | `AWAITING_PAYMENT`, `CONFIRMED`, `CANCELLED`, `EXPIRED` |
| `active` | `active` | `true` \| absent | `true` while `AWAITING_PAYMENT` or `CONFIRMED`; unset otherwise, so the partial unique index ignores ended sign-ups. Exception: a `CONFIRMED` sign-up with no account behind it (anonymised on account deletion, or a snapshot-only test seed) has no `active`, since it holds no place in a finished or cancelled competition |
| `holdExpiresAt` | `holdExpiresAt` | Instant \| absent | now + 30 minutes on creation (`bjj-platform.registration.hold`); unset when the sign-up leaves `AWAITING_PAYMENT`. The Checkout Session expires 2 minutes later |
| `unpaidSlot` | `unpaidSlot` | 0 \| 1 \| absent | while `AWAITING_PAYMENT`; unset when it leaves that status. Unique per competitor and competition, so at most two unpaid sign-ups exist at once (FR-041) |
| `displayName` | `displayName` | string | first and last name, copied from the profile; `Former competitor` after account deletion |
| `academy` | `academy` | `Academy` \| null | `name`, copied from the profile. A `gymId` from before spec 006 stays as history; nothing reads it |
| `affiliation` | `affiliation` | string \| null | copied from the profile |
| `academyKey` | `academyKey` | string \| null | Always `name:<normalised name>`. Normalisation: trim; collapse whitespace; lower-case; strip accents (spec 006; `competition.AcademyNames`). Start-up rewrites any stored key that differs, including the former `gym:<gymId>` keys, from the stored name (`#9012`) |
| `affiliationKey` | `affiliationKey` | string \| null | The affiliation normalised the same way, with no prefix. Rewritten at start-up the same way |
| `profileMismatch` | `profileMismatch` | boolean | true when the profile's belt or gender no longer matches the division |
| `acceptedPublicListingAt` | `acceptedPublicListingAt` | Instant | FR-012 |
| `acceptedTermsAt` | `acceptedTermsAt` | Instant | FR-012, terms of entry and waiver |
| `payment` | `payment` | `Payment` | see below |
| `refund` | `refund` | `Refund` \| absent | see below |
| `cancelledAt` / `cancelledBy` | same | Instant / string | `COMPETITOR` (own cancellation), `ADMIN` (organiser cancelled this sign-up), `COMPETITION` (organiser cancelled the competition), `SYSTEM` (a late payment refunded for want of a place) |
| `financialRecordsExpireAt` | same | Instant \| absent | account deletion + 6 years (FR-013); after it the retention sweep unsets `payment` and `refund` |
| audit | `createdAt`, `createdBy`, `updatedAt`, `updatedBy` | | |

`Payment`: `checkoutSessionId`, `checkoutUrl` (the open hosted page, returned
again while the hold lasts), `paymentIntentId`, `amountCents` (the
competition's fee when the sign-up started; a later fee change never touches
it), `currency` (`EUR`), `status` (`PENDING`, `PAID`, `FAILED`), `paidAt`,
`unconfirmedAlertedAt` (set once by the hold sweep when Stripe reports the
session paid but no webhook confirmed it; the hold is kept), `stripeAccount`
(the connected account the session was created on, spec 007 slice 6; absent
for the platform's own account, as on every sign-up before the organisation
connected one) and `applicationFeeCents` (the platform fee asked of Stripe, 0
while the rate is 0%). The status lookups and every refund use
`stripeAccount`, whatever the payment mode is later (`#9122`, `#9125`).

`Refund`: `refundId`, `amountCents`, `status` (`PENDING`, `REFUNDED`,
`FAILED`), `requestedAt`, `completedAt`, `failureReason`, `attempts` (how
many times Stripe was asked; the first uses the key `refund-<id>`, a retry of
a failed refund `refund-<id>-<attempts>`).

### Writes

- Created by `POST /api/v1/registration` after `BjjEireCompetition.placesTaken` is
  incremented with a guarded `$inc`, in `unpaidSlot` 0, else 1. If the insert
  hits the division index or both slots are taken, or Stripe cannot be
  reached, the document is removed (or never written) and the place given back.
- `AWAITING_PAYMENT → CONFIRMED` only from the verified webhook (guarded
  `findAndModify` on `status`).
- `AWAITING_PAYMENT → EXPIRED` from the `checkout.session.expired` webhook or
  the hold sweep (guarded on `status` and `holdExpiresAt`); the place is given
  back only when that update matched, so exactly once. The sweep waits until
  the hold and the 2-minute Checkout margin have passed and Stripe reports the
  session open or expired; a paid one is kept and alerted instead.
- `EXPIRED → CONFIRMED` when a payment arrives after the hold lapsed and a
  place can be taken again; otherwise `EXPIRED → CANCELLED` with a full refund.
- `CONFIRMED → CANCELLED` by `POST /api/v1/registration/{id}/cancel` (the
  owner; refund only before `registrationClosesAt`), the organiser's
  `POST /api/v1/competition/{id}/registration/{registrationId}/cancel` (refund
  as chosen), or `POST /api/v1/competition/{id}/cancel` (always refunded).
  Guarded on `status`; unsets `active`, sets `cancelledAt` and `cancelledBy`
  and, when refunded, `refund` with status `PENDING`; the place is given back.
  Stripe is then asked for the refund with the key `refund-<id>`, and
  `refund.refundId` and `refund.status` (`REFUNDED` at once, or `PENDING`) are
  recorded, or `FAILED` with `failureReason` when Stripe refuses.
- `refund.status` `PENDING`/`FAILED → REFUNDED` from the `refund.updated`
  webhook (status `succeeded`), and `PENDING → FAILED` from `refund.failed`
  (or a `failed`/`canceled` status). Matched by `metadata.registrationId` and
  `refund.refundId`; never set back from `REFUNDED`.
- `divisionId` changes on a `CONFIRMED` sign-up by the owner while
  registration is open, or by the organiser at any time (which also sets
  `profileMismatch`). Guarded on `status` and the old `divisionId`; the
  division index refuses a division the competitor already holds.
  `placesTaken` and `payment` are unchanged.
- The organiser's team merge rewrites `academy` and `academyKey`, or
  `affiliation` and `affiliationKey`, on every sign-up of one competition
  whose key is in the merged list.
- Account deletion first unsets `accountId` and `active`, sets `displayName` to
  `Former competitor` and `financialRecordsExpireAt` to now + 6 years on all
  the competitor's sign-ups. Deletion is allowed only once every active sign-up
  is in a finished or cancelled competition, so no place is released. A daily sweep unsets `payment` and `refund` on
  sign-ups past `financialRecordsExpireAt`.
- Cancelling a competition first ends its `AWAITING_PAYMENT` sign-ups
  (`EXPIRED`, place given back); a payment that arrives later is refunded.
- A profile save copies `displayName`, `academy`, `affiliation` and both keys
  to the competitor's active sign-ups in competitions that are not finished or
  cancelled, and sets `profileMismatch`.
- Every write evicts `ApiCache.COMPETITIONS_TAG`.

### Test seed

`seeder/data-test/bjjeire-competition-registrations/` (test dataset only; `_template.json` documents the shape) holds the sign-ups of the finished `acceptance-finished` competition: confirmed medallists and others, and one cancelled sign-up. Most are snapshot-only, with no `accountId` and no `active`, as after an account deletion; the two of `seeder/data-test/accounts/acceptance-medallist.json` keep their link. The seeder upserts these by id and `--prune` never deletes from this collection, because acceptance runs create sign-ups through the API.

### Read by other packages

`competition` and `account` read this collection by name, so they do not depend on `registration`, which depends on them. Keep these fields and their meaning:

- `competition.AcademySuggestionServiceImpl`: `status` and `academy.name` of `CONFIRMED` sign-ups, for academy suggestions (`#9013`).
- `competition.MongoDivisionSignUps`: `competitionId`, `divisionId`, `active` (division removal, `#5005`); `_id`, `status`, `displayName`, `academy.name`, `affiliation`, `academyKey`, `affiliationKey` (results and leaderboard).
- `account.AccountServiceImpl`: `accountId` (string or ObjectId), `active` (account deletion guard); `_id`, `competitionId`, `status` (medal history, `#5039`: only `CONFIRMED` sign-ups count as entered).

### Indexes (`config/MongoIndexInitializer`)

| Name | Keys | Options |
|---|---|---|
| `ux_registration_active_account_division` | `accountId`, `competitionId`, `divisionId` | unique, partial on `active: true` (FR-020) |
| `ux_registration_account_unpaid_slot` | `accountId`, `competitionId`, `unpaidSlot` | unique, partial on `unpaidSlot` existing (FR-041) |
| `ix_registration_competition_division_status` | `competitionId`, `divisionId`, `status` | competitor lists, division removal check |
| `ix_registration_account` | `accountId`, `createdAt` | my sign-ups, unpaid count |
| `ix_registration_status_holdExpiresAt` | `status`, `holdExpiresAt` | hold sweep |
| `ix_registration_financialRecordsExpireAt` | `financialRecordsExpireAt` | sparse, retention sweep |
| `ix_registration_checkoutSessionId` | `payment.checkoutSessionId` | webhook lookup |

Retired at startup (ADR-0019): `ux_registration_active_competitor_division`, `ux_registration_unpaid_slot` and `ix_registration_competitor`, the same indexes keyed on the old `competitorId`. `LegacyCollectionDropIT` covers it.

## StripeEvent

Webhook idempotency ledger.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | the Stripe event id; a redelivery fails the insert and is acknowledged without being applied |
| `type` | `type` | string | |
| `receivedAt` | `receivedAt` | Instant | |
| `expiresAt` | `expiresAt` | Instant | `receivedAt` + 30 days |
| `handled` | `handled` | boolean | true once the event's change is saved |

Index `ttl_stripeEvent_expiresAt` on `expiresAt`, `expireAfterSeconds: 0`.
Only the four handled Checkout event types are recorded. A redelivery of a
handled event is acknowledged without being applied; an entry left unhandled
(the apply failed, or the pod died) is applied again on Stripe's retry.
