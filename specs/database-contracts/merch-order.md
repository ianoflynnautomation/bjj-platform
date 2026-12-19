# Database contract: MerchOrder

BJJ Éire merch orders, by guests and account holders (ADR-0016, ADR-0019). Built in slice 3 of [specs/003-bjjeire-merch-shop/](../003-bjjeire-merch-shop/spec.md); linked to accounts by [specs/004-accounts-order-history/](../004-accounts-order-history/spec.md).

**Collections**: `MerchOrder`, `OrderStripeEvent`
**Java**: `com.bjjeire.api.order.MerchOrder` (embedded `OrderLine`, `DeliveryAddress`, `OrderPayment`, `OrderRefund`, `OrderDispatch`), `com.bjjeire.api.order.OrderStripeEvent`
**Seeder**: test dataset only, `seeder/data-test/orders/` (`_template.json` documents the shape): one confirmed order owned by `shopper@acceptance.bjj-platform.test` (`BJE-20260121-ACCNT1`), and one confirmed guest order under that email with no `accountId` (`BJE-20260110-GUEST1`, placed before the account existed, `#7012`), both seeded paid so acceptance needs no Stripe payment. `acceptance-order-states.json` adds one order in each state the organiser and an account see, with times relative to the seed run (`now-2h` and the like) so the dashboard always has sales and refunds today and this week: `BJE-20261201-DSPTCH` (dispatched with tracking), `-RFNDED` (refunded in full), `-RFFAIL` (refund `FAILED`, a guest order under `buyer@acceptance.bjj-platform.test`), `-SENDAA` and `-SENDBB` (paid in the last two hours, waiting to be sent), `-LATEPD` (paid late, automatic refund `FAILED`) and `-ABNDND` (expired unpaid). `--prune` never touches it. Real orders are written only through the API and by Stripe's webhook.
**API contract**: [../stc/shop/contract.yaml](../stc/shop/contract.yaml) (checkout, admin) and [../stc/accounts/contract.yaml](../stc/accounts/contract.yaml) (the account's orders)
**Design record**: [../003-bjjeire-merch-shop/data-model.md](../003-bjjeire-merch-shop/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `number` | `number` | string | **unique** (`ux_order_number`); `BJE-<yyyymmdd>-<6 base32>`, the Irish calendar day it was made |
| `accountId` | `accountId` | ObjectId string? | The account that placed the order while signed in (`#7007`, ADR-0019); absent for a guest order. Set at creation only, from the validated account token. Never returned by any route. Removed when the account is deleted |
| `releasedAt` | `releasedAt` | instant? | Set when the account the order belonged to, by `accountId` or by email, was deleted (accounts User Story 5, § Release). A released order never links to an account again, and its mails carry no account link. Served to the organiser as `AdminOrderDto.releasedAt` |
| `status` | `status` | enum | `AWAITING_PAYMENT`, `CONFIRMED`, `DISPATCHED`, `EXPIRED`, `REFUNDED` |
| `lines` | `lines` | `OrderLine[]` | 1–20 lines, at most 10 units each and 20 in all (research R7) |
| `itemsCents` | `itemsCents` | int | sum of the lines |
| `deliveryCents` | `deliveryCents` | int | `ShopSettings.deliveryFeeCents` when the order was made |
| `totalCents` | `totalCents` | int | `itemsCents + deliveryCents` |
| `locationId` | `locationId` | ObjectId string \| null | the one location the order was placed at. Copied from the products in the basket. A basket whose products name two locations is refused with 409 `urn:bjjeire:locations-differ` before any stock is held. Products that have no location yet still check out, and the order stores no location. The start-up move sets it on every row that lacks one |
| `currency` | `currency` | string | the selling location's currency when the order is made. A basket of products with no currency stored keeps `EUR` |
| `email` | `email` | string | lower-cased, ≤ 254. Personal data |
| `address` | `address` | `DeliveryAddress` | Personal data |
| `holdExpiresAt` | `holdExpiresAt` | instant? | set only while `AWAITING_PAYMENT`; creation + 30 minutes |
| `payment` | `payment` | `OrderPayment` | |
| `refund` | `refund` | `OrderRefund`? | |
| `dispatch` | `dispatch` | `OrderDispatch`? | set when the organiser marks it sent (#6019) |
| `createdOnUtc` | `createdAt` | instant | |
| `expiredAt` | `expiredAt` | instant? | |
| `refundedAt` | `refundedAt` | instant? | when Stripe reported the refund completed |
| `clientIp` | `clientIp` | string? | kept only while `AWAITING_PAYMENT`, for the unpaid-orders limit (research R7); removed on any change of state |
| `emailSlot` | `emailSlot` | int? | 0–2 while `AWAITING_PAYMENT`: which of the email's three unpaid places the order holds. Unique per email (`ux_order_unpaid_email_slot`), so the limit is exact under concurrency, as registration's `unpaidSlot`. Removed on any change of state, which frees the place |
| `ipSlot` | `ipSlot` | int? | the same per client address (`ux_order_unpaid_ip_slot`); absent when the address is unknown |
| `retainUntil` | `retainUntil` | instant? | TTL (`ttl_order_retainUntil`): `paidAt` + 6 years for a paid order (FR-022), `expiredAt` + 30 days for an unpaid one. An order still awaiting payment has none, so an unconfirmed payment is never lost |
| `channel` | `channel` | enum? | `ONLINE` or `POS` (spec 010 slice S9, `#9251`). Absent means `ONLINE`. A `POS` order is a merch sale at the front desk: written once when the sale completes, `DISPATCHED` at once (handed over), with no email, address or Stripe Checkout, and `payment.status` `PAID`. Its money is the gym ledger's (`invoices`), so the shop refuses to refund it (409 `urn:bjjeire:desk-sale`) |
| `saleId` | `saleId` | ObjectId string? | For `POS`: the desk sale (`sales`). Unique (`ux_order_sale`, partial on `saleId` existing), so a redelivered sale event records one order |

### OrderLine (embedded)

A snapshot taken when the order is made: a later edit of the product never changes a past order (FR-007, `#6015`).

| Field | Type | Notes |
|---|---|---|
| `productId` | ObjectId string | |
| `productName` | string | snapshot |
| `kind` | enum | snapshot |
| `sizeId` | enum | `XS` … `XXL` |
| `quantity` | int | 1–10 |
| `unitPriceCents` | int | snapshot of `Product.priceCents` |
| `photo` | string? | snapshot of the first photo's hash |

### DeliveryAddress (embedded)

| Field | Notes |
|---|---|
| `name` | 1–100 |
| `line1` | 1–100 |
| `line2` | 0–100, optional |
| `town` | 1–60 |
| `county` | 1–60 |
| `postcode` | upper-cased. `IE`: optional, an Eircode when given. `GB`: required, starts `BT` |
| `country` | `IE` or `GB` (Northern Ireland only) |
| `phone` | optional, ≤ 30 |

### OrderPayment (embedded)

`checkoutSessionId`, `checkoutUrl`, `paymentIntentId?`, `status` (`PENDING`, `PAID`, `FAILED`), `paidAt?`, `unconfirmedAlertedAt?` (set once when the hold sweep found the session paid with no webhook), `stripeAccount?` (the connected account the session was created on, spec 007 slice 6; absent for the platform's own account, as on every order before the organisation connected one) and `applicationFeeCents` (the platform fee asked of Stripe, 0 while the rate is 0%). The status lookups and every refund of the order use `stripeAccount`, whatever the payment mode is later (`#9122`, `#9125`). No card details (FR-010).

### OrderRefund (embedded)

`refundId?`, `amountCents`, `status` (`PENDING`, `REFUNDED`, `FAILED`), `attempts`, `requestedAt`, `completedAt?`, `failureReason?`, `requestedBy?`. Two things write it:

- the automatic refund of a late payment with no stock left (FR-013), with no `requestedBy`. It mails the shopper when it is made;
- the organiser's cancellation (#6020), with `requestedBy` set to the organiser. The order moves to `REFUNDED` with the refund `PENDING` before Stripe is asked, under `order-refund-<orderId>-<attempt>`. The shopper is mailed once, when the refund completes, from the organiser's request or from Stripe's `refund.*` webhook, whichever records it first. A refund Stripe failed is `FAILED` (shown as "refund pending", alerted, #6021); asking again retries it under the next attempt's key.

### OrderDispatch (embedded)

`dispatchedAt`, `trackingReference?` (≤ 100), `by` (the organiser). Set once, when a `CONFIRMED` order moves to `DISPATCHED`.

### State transitions

Each is one `findAndModify` guarded on the status it leaves, so a redelivered event, a second pod or the sweep applies it once.

| From | To | Trigger | Stock (through `product.StockLedger`) |
|---|---|---|---|
| — | `AWAITING_PAYMENT` | `POST /api/v1/order`, every line held | `held += q` |
| `AWAITING_PAYMENT` | `CONFIRMED` | signed `checkout.session.completed` (paid) or `async_payment_succeeded` | `stock -= q`, `held -= q` |
| `AWAITING_PAYMENT` | `EXPIRED` | `checkout.session.expired`, `async_payment_failed`, or the hold sweep | `held -= q` |
| `EXPIRED` | `CONFIRMED` | a late payment, the stock can be taken again | `stock -= q` |
| `EXPIRED` | `REFUNDED` | a late payment, the stock is gone: full automatic refund | none |

### Indexes

`ux_order_number` (unique), `ix_order_status_created`, `ix_order_refundStatus_created` (`refund.status`, `createdAt` descending: the admin overview's unsettled refunds and the list filtered to them), `ix_order_account_created` (`accountId`, `createdAt` desc; partial on `accountId` existing: the account's orders, `#7008`), `ix_order_guest_email_created` (`email`, `createdAt` desc; not partial, because a partial filter cannot say "field absent": guest orders under an account's verified email, `#7012`), `ix_order_checkoutSessionId` (`payment.checkoutSessionId`: the return page's `checkout-status`, `#7011`), `ix_order_paidAt` (sparse), `ix_order_refundedAt` (sparse), `ix_order_hold` (`status`, `holdExpiresAt`), `ux_order_unpaid_email_slot` and `ux_order_unpaid_ip_slot` (unique, partial on the slot existing), `ux_order_sale` (unique, partial on `saleId` existing), `ttl_order_retainUntil` (`expireAfterSeconds: 0`). Declared in `config/MongoIndexInitializer`.

## OrderStripeEvent

The shop webhook's idempotency ledger, separate from registration's `StripeEvent`, because Stripe sends one event id to both endpoints (research R2).

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | the Stripe event id |
| `type` | `type` | string | |
| `receivedAt` | `receivedAt` | instant | |
| `handled` | `handled` | boolean | true once the change is saved; an unhandled entry is applied again on Stripe's retry |
| `expiresAt` | `expiresAt` | instant | `receivedAt` + 30 days; TTL `ttl_orderStripeEvent_expiresAt` |

Only events whose object has `metadata.bjjeireKind = order` are recorded.

## Removed (ADR-0019)

`accessKeyHash` and `accessKey` (ADR-0018, superseded): an order is read only by the account it is linked to, or by the organiser. Nothing was live, so no document is migrated; an old document's leftover key fields are ignored.

## Linked orders (read rule)

An account sees, when the orders are read (`#7007`, `#7008`, `#7012`):

- the orders with `accountId` equal to its id and no `releasedAt`; and
- while the account has an email, the guest orders (`accountId` and `releasedAt` absent or null) whose `email` equals it. Both emails are stored lower-cased and trimmed, so this ignores letter case and surrounding spaces and nothing else (`#7014`). An account with no email sees no guest orders (`#7013`).

The list, the single-order read, the release and the inactivity blocker use the same rule (`order.LinkedOrders`). Nothing is written to a guest order when it links.

## Release (on account deletion)

When an account is deleted (`AccountDeleting`, [account.md](account.md) § Account deletion), every order linked to it by the rule above gets `releasedAt` = now and loses `accountId` (`#7023`). An order already released is left as it is, so releasing twice changes nothing. Status, payment, refund, lines, delivery, `email` and `retainUntil` are untouched:

- a released order never links again, whatever account later has its email; a guest order placed with that email after the deletion links as usual (`#7024`);
- the organiser still dispatches, cancels and refunds it, and its mails go to its `email` with no account link (`#7025`); the organiser's list shows `releasedAt`;
- `ttl_order_retainUntil` removes it at `retainUntil` like any other order (`#7026`).

`AuditLog` gets `AccountOrdersReleased`: the account id, the released order ids and their count, with the deletion's actor. No email or name (FR-026). An undispatched paid order never blocks the holder's own deletion (FR-021).
