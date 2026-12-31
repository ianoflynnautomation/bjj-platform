---
feature: shop
ssot: specs/features/shop.md
database: specs/database-contracts/store.md, specs/database-contracts/product.md, specs/database-contracts/merch-order.md, specs/database-contracts/shop-settings.md
api_package: com.bjjeire.api.store, com.bjjeire.api.product, com.bjjeire.api.order
spa: src/bjjeire-app/src/features/stores, src/bjjeire-app/src/features/merch, src/bjjeire-app/src/features/merch-admin
acceptance: bjjeire-tests/tests/features/stores/
status: living
---

# STC: Shop

**Requirements**: `bjjeire/requirements` · epic `&4` (directory; `#4001`–`#4004`, `#4006`, `#4007` withdrawn by spec 006, `#4005` stands) · merch epic (`#6001`–`#6028`, provisional; added as their slices ship: `#6026`, `#6027` with slice 0; `#6001`–`#6004`, `#6013`–`#6017` with slice 2; `#6005`–`#6012` with slice 3; `#6018`–`#6021` and the orders half of `#6025` with slice 4; the SPA half of `#6026` and `#6028` with US7; `#6028` withdrawn by spec 006)

## User intent

A visitor opens Shop (formerly Stores) and sees published stores they can scan and search.
Search is client-side. There is no county filter. The Stores feature flag
fails closed.

The living feature spec still says “authenticated writes”. The **controller
is GET-only** today. This overlay describes the served surface.

Narrative SSOT: [specs/features/shop.md](../../features/shop.md).

## Acceptance criteria

### `#4001` — List published stores (P1)

> **Withdrawn by spec 006 (2026-12-03).** The directory is retired ([platform](../platform/spec.md)); the id is kept and nothing tests it.

Given published stores exist,
When a client calls `GET /api/v1/store`,
Then the response is `PagedResponse<StoreDto>` ordered by name,
And inactive stores are excluded.

**Owns**: T2 `StoreMongoRepositoryIT`.

### `#4002` — Client-side name search (P1)

> **Withdrawn by spec 006 (2026-12-03).** The directory is retired ([platform](../platform/spec.md)); the id is kept and nothing tests it.

Given a loaded stores page,
When the visitor types a name,
Then only matching cards remain.

**Owns**: T4 `shop-page.integration.test.tsx`.

### `#4003` — Empty, error, pagination (P2)

> **Withdrawn by spec 006 (2026-12-03).** The directory is retired ([platform](../platform/spec.md)); the id is kept and nothing tests it.

Given no stores / 500,
When the visitor is on Shop,
Then the matching empty or error state is shown.
Given more than one page,
When the visitor pages,
Then each page is a distinct slice.

**Owns**: T4 page integration.

### `#4004` — Pagination query validation (P2)

> **Withdrawn by spec 006 (2026-12-03).** The directory is retired ([platform](../platform/spec.md)); the id is kept and nothing tests it.

When `page` is not a number,
Then the API returns 400.

**Owns**: T1 `StoreControllerTest`.

### `#4005` — The section is called Shop (P1)

Given a visitor on any page,
When they look at the site navigation,
Then the entry that said "Stores" says "Shop" and opens `/shop`,
And no visible text calls the section "Stores".

**Owns**: T3 `use-nav-items.unit.test.tsx`, `ui-content-shop-name.unit.test.ts`; T4 `shop-page.integration.test.tsx` (heading), `document-title.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#4006` — The directory is unchanged on Shop (P1)

> **Withdrawn by spec 006 (2026-12-03).** The directory is retired ([platform](../platform/spec.md)); the id is kept and nothing tests it.

Given published directory stores,
When a visitor opens Shop,
Then they see the same store cards, order, search, empty state and error handling that Stores had.

**Owns**: T4 `shop-page.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#4007` — Old Stores addresses lead to Shop (P1)

> **Withdrawn by spec 006 (2026-12-03).** Old `/stores` addresses now lead to the closure page ([`#9002`](../platform/spec.md)).

Given a link or bookmark to `/stores` or anything under it,
When a visitor follows it,
Then they land on `/shop` (history replaced),
And the site map lists `/shop` and not `/stores`.
Given the `Stores` and `Merch` switches are both off,
When a visitor opens `/stores` or `/shop`,
Then they land on the default page as before.
(With `Merch` on they reach Shop: `#6028`.)

**Owns**: T4 `app-routes.integration.test.tsx`; T3 `sitemap.unit.test.ts`. **T6**: `bjjeire-tests`.

### `#6026` — Merch switched off leaves only the directory (P1)

Given the `Merch` switch is off (the default, `FEATURE_MERCH=false`),
When anyone calls a product or order route (`/api/v1/product/**`, `/api/v1/order/**`, including the shop's webhook),
Then the API answers 404 `urn:bjjeire:not-found` with a `traceId`, before authentication, whatever the token,
And `GET /api/v1/featureflag` reports `"Merch": false`,
And the SPA treats an unreachable flag service as merch off,
And `/shop/products/:slug`, `/shop/basket`, `/shop/checkout`, `/shop/checkout/complete`, `/admin/shop` and `/admin/shop/products/:id` land on the default page with no product or order request,
And the navigation shows no basket, on a wide screen or in the phone menu,
And Shop shows the directory with no merch section and no product request.

**Owns**: API side: T1 `MerchFeatureGateFilterTest`, `FeatureFlagDefaultsTest`, `FeatureFlagServiceTest`, `CrossCuttingFilterTest`; T2 `MerchFeatureOffIT`. SPA side: T4 `app-routes.integration.test.tsx` (merch addresses), `shop-page-merch.integration.test.tsx` (no product request); T3 `feature-flag-resolve.integration.test.ts`, `navigation.unit.test.tsx` (no basket). **T6**: `bjjeire-tests`.

### `#6027` — Merch switched on changes nothing a browsing visitor did (P1)

Given the `Merch` switch is on or off,
When a visitor browses gyms, events, competitions or the store directory,
Then nothing needs an account and nothing changed,
And read-only mode still answers 405 for directory writes,
And registration's Stripe webhook still handles every sign-up event, while acknowledging and ignoring objects marked `bjjeireKind = order`.

**Owns**: T1 `MerchFeatureGateFilterTest`, `StripePaymentGatewayTest`; T2 `MerchFeatureOffIT`, `StripeWebhookIT`, the existing directory and registration suites.

### `#6028` — Directory switched off with merch on keeps Shop (P1)

> **Withdrawn by spec 006 (2026-12-03).** There is no directory to switch off; Shop is merch only ([`#9007`](../platform/spec.md)).

Given the `Stores` switch is off and the `Merch` switch is on,
When a visitor opens the site,
Then the navigation has a Shop entry that opens `/shop`,
And `/shop` shows the Shop heading and the merch section,
And there is no directory, no directory search and no `GET /api/v1/store` request, not even when the Shop entry is hovered or focused,
And an old `/stores` link still lands on `/shop`,
And, when every other page is off too, the home address lands on `/shop`,
And a page failure says Shop could not be loaded, not that the stores failed.
This deliberately differs from Competitions (`#3015`), where the page goes away with its directory.
With no product published, Shop shows its heading only, with no placeholder (`#6003`).

**Owns**: T4 `app-routes.integration.test.tsx`; T3 `use-nav-items.unit.test.tsx` (the Shop entry), `route-prefetch.unit.test.ts` (hovering or focusing the Shop entry requests no stores). **T6**: `bjjeire-tests`.

### `#6001` — The merch section on Shop (P1)

Given published products and the `Merch` switch on,
When a visitor opens `/shop`,
Then a "BJJ Éire merch" section above the directory search shows each product from `GET /api/v1/product` (one page of 100), by kind then name,
And each card shows the first photo (`/api/v1/product/photo/{sha256}`, never cropped), name, kind, euro price and "Out of stock" when no size can be bought,
And drafts and hidden products are never listed.
Given the products request is loading or fails,
Then the directory shows without the section and without an error.

**Owns**: T2 `ProductMongoRepositoryIT`, `ProductIT`, `ProductPhotoIT`; T4 `shop-page-merch.integration.test.tsx`; T0 `product.pact.test.ts`. **T6**: `bjjeire-tests`.

### `#6002` — The product page (P1)

Given a published product,
When a visitor opens `/shop/products/{slug}`,
Then they see its photos, description, price and every size it comes in, XS first,
And a size with nothing available beyond what checkouts hold is shown as sold out and cannot be chosen,
And the API shows each size's `available` and `soldOut`, never `stock` or `held`.
Given a draft, hidden or unknown product,
Then `GET /api/v1/product/{slug}` is 404 and the page says "Product not found" with a link back to Shop.

**Owns**: T1 `ProductRulesTest`; T2 `ProductIT`, `ProductPhotoIT`; T4 `product-page.integration.test.tsx`; T0 `product.pact.test.ts`. **T6**: `bjjeire-tests`.

### `#6003` — No product, no section (P1)

Given no product is published,
When a visitor opens Shop,
Then `GET /api/v1/product` returns an empty page, and there is no merch section and no placeholder.

**Owns**: T2 `ProductIT`, `ProductMongoRepositoryIT`; T4 `shop-page-merch.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6004` — The directory's search and paging leave the merch section alone (P1)

Given the merch section is shown,
When the visitor searches or pages the directory,
Then only the directory changes, and the products are not fetched again.

**Owns**: T4 `shop-page-merch.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6013` — The organiser saves a draft and adds its photos (P1)

Given the organiser is signed in,
When they `POST /api/v1/product/admin` with name, slug, kind, description, price and at least one size with its stock,
Then it is stored as a `DRAFT` with version 0 that visitors cannot see,
And `POST /api/v1/product/admin/{id}/photo` adds a JPEG, PNG or WebP of up to 5 MB (by its first bytes) to the end of its photos, stored once per content in GridFS `productPhotos`,
And invalid fields are 400 with PascalCase `errors[].field`, an unsupported image is 415 `unsupported-image`, over 5 MB is 413 `payload-too-large`, and a seventh photo is 409 `too-many-photos`.

**Owns**: T1 `ProductControllerTest`, `ProductRulesTest`; T2 `ProductAdminIT`, `ProductPhotoUploadIT`; T4 `admin-shop-products.integration.test.tsx`; T3 `product-form.unit.test.ts`. **T6**: `bjjeire-tests` (local organiser sign-in).

### `#6014` — Publish and hide (P1)

Given a draft with 1–6 photos and at least one size,
When the organiser publishes it,
Then visitors see it; without a photo or size it is 409 `product-not-publishable`.
When the organiser hides it,
Then visitors no longer see it and its page is 404; a hidden product can be published again.
An edit of a published product must leave it publishable. Only a draft can be deleted (409 `product-not-draft` otherwise).

**Owns**: T1 `ProductRulesTest`; T2 `ProductAdminIT`; T4 `admin-shop-products.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6015` — A price change applies to new checkouts (P1)

Given a product,
When the organiser changes its price,
Then the next public read shows the new price.
And an order already paid keeps the unit prices and delivery fee it was made with (`OrderIT`).

**Owns**: T2 `ProductAdminIT`, `OrderIT`; T4 `admin-shop-products.integration.test.tsx`.

### `#6016` — Stock shows straight away (P1)

Given a product size,
When the organiser sets its stock (`PUT /api/v1/product/admin/{id}/stock`, or the full update),
Then the next public read shows the new availability (on another API replica within 30 seconds, when its merch cache expires),
And stock below what checkouts hold is 409 `stock-below-held` naming the number held, removing a size with holds is 409 `size-has-holds`, and a write from a stale version or after a hold changed is 409.

**Owns**: T1 `ProductRulesTest`, `ApiCacheTest`; T2 `ProductAdminIT`; T3 `merch-query-options.unit.test.ts`; T4 `admin-shop-products.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6017` — Only the organiser manages products (P1)

Given anyone who is not the organiser (anonymous, competitor, scope-less competitor, workforce reader),
When they call any `/api/v1/product/admin/**` route, the photo upload included,
Then they get 401 (anonymous) or 403, and nothing changes.

**Owns**: T2 `ProductAdminIT`, `ProductPhotoUploadIT`, `MerchRouteAuthorizationIT`; T4 `admin-shop-products.integration.test.tsx` (signed out, nothing requested).

### `#6005` — The basket (P1)

Given a product size in stock,
When a shopper adds it to the basket,
Then the basket shows it with quantity, item price and running total, and the shopper can change the quantity or remove it.
The basket is kept in this browser (`localStorage` `bjjeire-basket`) as `{productId, sizeId, quantity}` only; prices are read fresh from the catalogue. A line holds at most 10 and the basket at most 20, never more than is available; `POST /api/v1/order` refuses more with 409 `basket-too-large`, and a quantity of 0 with 400.

**Owns**: T1 `OrderRulesTest`; T2 `OrderIT`; T3 `basket.unit.test.ts`; T4 `basket-checkout.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6006` — The full amount and delivery details before paying (P1)

Given a basket,
When the shopper goes to pay (`/shop/checkout`),
Then they see the items, the flat delivery fee (`GET /api/v1/order/delivery`) and the total, and are asked for a name, an email and a delivery address,
And only the Republic of Ireland and Northern Ireland (`GB` with a `BT` postcode) are accepted; anything else is 409 `delivery-not-available` before payment, and an Irish postcode that is given must be an Eircode (400).
The order goes to Stripe Checkout at the shop's own prices, one line per order line plus delivery, with the address as the payment's shipping address.

**Owns**: T1 `OrderRulesTest`, `StripeShopPaymentGatewayTest`; T2 `OrderIT`; T4 `basket-checkout.integration.test.tsx`; T0 `order.pact.test.ts`. **T6**: `bjjeire-tests` (Stripe test mode).

### `#6007` — A successful payment confirms the order (P1)

Given a shopper paying for a basket,
When the shop's signed webhook (`POST /api/v1/order/stripe-webhook`) reports the Checkout Session paid,
Then the order is `CONFIRMED`, each size's stock goes down by the quantity bought, and one confirmation mail is sent with the items, the amount paid, the delivery address and "View your order", a link to `/account/orders/{id}` (ADR-0019),
And the same event, or a second event for the same payment, changes nothing. The page Stripe returns to (`/shop/checkout/complete?session_id=…`) asks `checkout-status` every 2 seconds, up to 30 times, until the payment is confirmed, then empties the basket.

**Owns**: T2 `OrderWebhookIT`; T4 `checkout-complete-page.integration.test.tsx`. **T6**: held (`bjjeire-tests` § Held: the suite cannot complete a Stripe test-mode payment; needs a way to finish one).

### `#6008` — A failed or abandoned payment releases the stock (P1)

Given a shopper paying for a basket,
When the payment fails or is abandoned (`checkout.session.expired`, `checkout.session.async_payment_failed`, or the hold sweep finds the session closed),
Then the order is `EXPIRED`, no money is taken, and its holds are released.
While the hold lasts, the open session is offered again: from the basket in the tab that started it, and to an account holder by `POST /api/v1/account/orders/{id}/checkout`; after it, 409 `hold-expired`.

**Owns**: T2 `OrderWebhookIT`, `OrderHoldSweepIT`, `AccountOrderIT` (return to payment); T4 `account-orders-page.integration.test.tsx` and `basket-checkout.integration.test.tsx`. **T6**: held (`bjjeire-tests` § Held: the suite cannot complete a Stripe test-mode payment; needs a way to finish one).

### `#6009` — The last items are never sold twice (P1)

Given the last items of a size,
When two shoppers try to buy them at the same moment,
Then only as many as are in stock are held; the other shopper gets 409 `size-sold-out` or `basket-changed` and is not charged,
And a payment that arrives after its hold ended is confirmed if the stock can be taken again, and otherwise refunded in full automatically (FR-013).

**Owns**: T2 `OrderConcurrencyIT`, `StockLedgerIT`, `OrderWebhookIT` (late payment). Not T6.

### `#6010` — The shopper is told what changed (P1)

Given a basket holding a size that has since sold out, a product off sale, a price that changed, or a delivery fee that changed,
When the shopper goes to pay,
Then 409 `basket-changed` lists each line (`SOLD_OUT` with `nowAvailable`, `PRICE_CHANGED` with `nowPriceCents`, `UNAVAILABLE`) and `nowDeliveryCents`, nothing is held or charged, and the SPA lists each change and updates the basket.
Each line sends the price the shopper saw (`unitPriceCents`) and the body the fee they saw (`deliveryCents`), so nobody pays a price they were not shown.

**Owns**: T2 `OrderIT`; T4 `basket-checkout.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6011` — The order page from the email link (P1) — _Withdrawn 2026-11-29_

Replaced by the account (ADR-0019, accounts User Story 2): an order is read only by the account it is linked to
(`#7008`, `#7009`, `#7010`), every order mail links to `/account/orders/{id}` (`#7018`), and the page Stripe returns to
shows only the order number and payment state (`#7011`). The id is kept and never reused.

### `#6012` — Guest checkout (P1)

Given a visitor with no account,
When they buy merch,
Then they check out with a name and email, and are never asked to sign in: the order routes need no token and the SPA sends none.
At most 3 unpaid orders at once per email and per client address (409 `too-many-unpaid`); exact under any concurrency, because each unpaid order holds one of three slots per email and per address (unique indexes), freed when it is confirmed, expires or is refunded.

**Owns**: T2 `OrderIT`, `MerchRouteAuthorizationIT`; T4 `basket-checkout.integration.test.tsx`, `api-client.integration.test.ts`. **T6**: `bjjeire-tests`.

### `#6018` — The organiser's orders list and export (P2)

Given orders,
When the organiser opens the Orders tab of `/admin/shop` (`GET /api/v1/order/admin`),
Then each order shows its number, date, items and sizes, amount paid, the shopper's name, email and delivery address, and its status, newest first,
And the list can be filtered by status, and paged,
And `?format=csv` exports every matching order as `order-<Irish date>.csv`, with a value a spreadsheet would run as a formula escaped, and a front-desk sale's name, email, phone and address columns blank,
And an order Stripe has paid but no webhook confirmed is marked for the organiser to check.

**Owns**: T2 `OrderAdminIT`; T4 `admin-shop-orders.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6019` — Mark an order dispatched (P2)

Given a confirmed order,
When the organiser marks it dispatched, with an optional tracking reference of up to 100 characters,
Then it is `DISPATCHED` and the shopper is mailed, with the tracking reference when given,
And an order that is not paid and waiting is 409 `order-not-confirmed`, and a second dispatch changes nothing.

**Owns**: T2 `OrderAdminIT`; T4 `admin-shop-orders.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6020` — Cancel with a full refund (P2)

Given a confirmed order not yet dispatched,
When the organiser cancels it after a warning,
Then the full amount is refunded to the original payment method under `order-refund-<id>-<attempt>`, the stock returns, the order is `REFUNDED`, and the shopper is mailed once the refund completes, from the request or from Stripe's `refund.*` webhook,
And a dispatched order is refunded only after a second warning that the goods have left (409 `dispatched-needs-confirmation` without it), and keeps its stock out,
And an unpaid order is 409 `order-not-refundable`, and a second refund changes nothing,
And a refund saved but never sent to Stripe is sent under its first key when the organiser asks again.

**Owns**: T2 `OrderAdminIT`, `OrderRefundWebhookIT`; T4 `admin-shop-orders.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6021` — A refund Stripe cannot complete (P2)

Given a refund Stripe refuses, or later reports `failed` or `canceled`,
When it fails,
Then the order shows "refund pending" (refund status `FAILED`, with Stripe's reason), `order.refund.failures` counts it and an `ALERT` is logged for the organiser to resolve by hand,
And asking again retries it under the next attempt's key,
And this holds for a late payment's automatic refund too: the order shows "Paid late" with the refund pending, and a retry closes it as `REFUNDED` with the sold-out refund mail, no stock returned, and Stripe's later webhook retry of the payment changes nothing.

**Owns**: T2 `OrderAdminIT`, `OrderRefundWebhookIT`; T4 `admin-shop-orders.integration.test.tsx`.

### `#6025` — Only the organiser (orders half) (P2)

Given anyone who is not the organiser (anonymous, competitor, scope-less competitor, workforce reader),
When they call any `/api/v1/order/admin/**` route (list, export, dispatch, refund, settings),
Then they get 401 (anonymous) or 403, and nothing changes.
The dashboard half is below.

**Owns**: T2 `OrderAdminIT`, `MerchRouteAuthorizationIT`; T4 `admin-shop-orders.integration.test.tsx` (signed out, nothing requested).

### `#6022` — Sales totals for a period (P2)

Given orders over time,
When the organiser opens the admin area's Sales tab (`/admin/shop/dashboard`; `/admin/dashboard` until spec 010 slice S5) and picks a period (`GET /api/v1/order/admin/dashboard?period=`): today, last 7 days, last 30 days, this year, or two dates,
Then the dashboard shows the number of orders paid in the period, the money they took (delivery included), the refunds completed in the period and the net (taken less refunded),
And every period is whole Irish calendar days ending today, midnight to midnight in `Europe/Dublin`, summer time included,
And an order counts in the period it was paid in, and its refund in the period the refund completed in, so a refund this week of an order paid last week counts as refunded this week and not as taken,
And the figures equal a sum over the orders list read the same way (FR-026, SC-005),
And two dates without both, with the first after the second, or outside 2000-01-01 to today, are 400 `urn:bjjeire:bad-request`; with no period it is today.

**Owns**: T1 `SalesDashboardTest` (periods, summer time, sums); T2 `DashboardIT` (matches the orders list, 400). T4 `admin-shop-dashboard.integration.test.tsx` (period picker, totals). **T6**: `bjjeire-tests`.

### `#6023` — Best sellers by product and size (P2)

Given orders paid in a period,
When the organiser views the dashboard,
Then each product sold shows its units and the money its lines took, per size and in total, best sellers first: by units, then money,
And a product is named as it is now, or by the name it was sold under once it is deleted,
And a period with no sales says so.

**Owns**: T1 `SalesDashboardTest`; T2 `DashboardIT` (one smoke); T4 `admin-shop-dashboard.integration.test.tsx`.

### `#6024` — Stock left, low and sold out (P2)

Given products,
When the organiser views the dashboard,
Then every size of every product, in any status, shows what is left to sell (stock less what unpaid checkouts hold), by product name then size,
And a size with 5 or fewer left is marked low, and one with none left is marked sold out.

**Owns**: T1 `SalesDashboardTest`; T2 `DashboardIT` (holds and sales counted); T4 `admin-shop-dashboard.integration.test.tsx`. **T6**: `bjjeire-tests`.

### `#6025` — Only the organiser (dashboard half) (P2)

Given anyone who is not the organiser (anonymous, account holder, scope-less account, workforce reader),
When they call `GET /api/v1/order/admin/dashboard`,
Then they get 401 (anonymous) or 403,
And the Dashboard tab asks for the organiser sign-in and requests nothing.

**Owns**: T2 `DashboardIT`; T4 `admin-shop-dashboard.integration.test.tsx` (signed out, nothing requested).

## Executable contract

See [contract.yaml](contract.yaml).

## Traceability

See [traceability.md](traceability.md).
