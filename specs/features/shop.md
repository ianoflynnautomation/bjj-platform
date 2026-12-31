# Feature: Shop

**Status**: Living. Part 1 (the store directory) and User Story 4: Withdrawn by spec 006 (2026-12-03); Shop is BJJ Éire merch only ([platform.md](platform.md) `#9007`). Part 2 (BJJ Éire merch) is shipped, from the design record [specs/003-bjjeire-merch-shop/](../003-bjjeire-merch-shop/spec.md): the plumbing, the catalogue with the organiser's product admin, the basket, guest checkout and order page, the organiser's orders, refunds and delivery fee, the sales and stock dashboard, and Shop with only merch on.
**Design record**: [../003-bjjeire-merch-shop/](../003-bjjeire-merch-shop/spec.md)
**Database**: [store.md](../database-contracts/store.md) (directory, withdrawn), [product.md](../database-contracts/product.md), [merch-order.md](../database-contracts/merch-order.md), [shop-settings.md](../database-contracts/shop-settings.md) (merch)
**API**: `/api/v1/store` (directory: 410 Gone for one release, then removed; `#9004`), `/api/v1/product` (merch catalogue and product admin), `/api/v1/order` (guest orders, the delivery fee and the shop's Stripe webhook)
**SPA route**: `/shop` (merch only; a stale query is dropped, `#9009`). The old `/stores` address, and anything under it, redirects to the closure page `/directory-closed` (`#9002`). Merch: `/shop/products/:slug`, `/shop/basket`, `/shop/checkout`, `/shop/checkout/complete`, `/admin/shop`, `/admin/shop/products/:id`.
**Feature flags**: `Merch` (BJJ Éire merch, `FEATURE_MERCH`, fail-closed, off by default; ADR-0016). Shop and its navigation entry are there while it is on. `Stores` is removed by spec 006 (`#9011`).
**Acceptance**: `bjjeire-tests/specs/features/shop.md`, `bjjeire-tests/tests/features/stores/`
**Requirements**: `bjjeire/requirements` · epic `&4` (`#4001`–`#4007`) · merch epic (`#6001`–`#6028`, provisional)

The section visitors used to know as Stores is called **Shop**. Only the
visible name and the address changed. The directory's API, collection, flag
and test ids keep their store names, so no published contract moved.

# Part 1: Directory

> **Withdrawn by spec 006 (2026-12-03).** The store directory is retired ([platform.md](platform.md), ADR-0020). `#4001`–`#4007` keep their ids and are not tested; User Story 4's `/stores` redirect now leads to the closure page (`#9002`). The Shop name (`#4005`) stands.

## User Story 1 — Browse stores (P1)

1. Given available stores, when a visitor opens Shop, then the store list is displayed
2. Given stores are published, when a client opens the directory, then each published store is returned with its details
3. Given stores are published, when a client opens the directory, then they are ordered by name

## User Story 2 — Search (P1)

1. Given a store name / part of a name, when a visitor searches, then only that store is displayed

Search matches the store name only and is client-side. No county filter.

## User Story 3 — Empty and error (P2)

Same empty / network / server-error pattern as gyms.

## User Story 4 — Stores becomes Shop (P1)

> Withdrawn by spec 006 (2026-12-03), except the name Shop (`#4005`). Old `/stores` links land on the closure page (`#9002`).

1. `#4005`: Given a visitor on any page, when they look at the site navigation, then the entry that said "Stores" says "Shop" and opens the Shop page; no visible text calls the section "Stores"
2. `#4006`: Given published directory stores, when a visitor opens Shop, then they see the same store cards, order, search, empty state and error handling that Stores had
3. `#4007`: Given a link or bookmark to the old Stores address, when a visitor follows it, then they land on the Shop page, and the site map lists only the Shop address

The page heading and tab title say Shop. Directory copy that names the items
still says stores (the search label, the counts, the "No Stores Found" empty
state), because those are stores. The redirect goes through the `Stores`
switch and the `Merch` switch: with both off, `/stores` and `/shop` land on the default page as before.

## Requirements

- **FR-001**: Public `GET /api/v1/store` returns `PagedResponse<StoreDto>`
- **FR-002**: Default order is name
- **FR-003**: Public reads, authenticated writes
- **FR-004**: The section is called Shop at `/shop`; `/stores/*` redirects there with `replace`; the site map lists `/shop` and not `/stores`

## Success criteria

- **SC-001**: A visitor can isolate a seeded store with search
- **SC-002**: Directory browsing shows no change in behaviour apart from the new name and address

# Part 2: BJJ Éire merch

The `Merch` switch is off by default. While it is off, every product and
order route answers 404 ahead of sign-in (`#6026`), Shop requests no product,
and nothing a visitor already does changed (`#6027`). Decisions:
[ADR-0016](../../docs/adr/0016-bjjeire-merch-guest-checkout.md).

## User Story 5 — Shopper browses BJJ Éire merch at the top of Shop (P1)

A visitor opens Shop and first sees BJJ Éire's own merch in a featured
section, above the directory.

1. `#6001`: Given published products, when a visitor opens Shop, then a "BJJ Éire merch" section above the directory search shows each product with photo, name, kind, price in euro and an "Out of stock" mark when no size is in stock
2. `#6002`: Given a published product, when a visitor opens it, then they see its photos, description, price and every size it comes in, with sold-out sizes shown and not selectable
3. `#6003`: Given no product is published, when a visitor opens Shop, then there is no merch section and no placeholder, and the directory shows as before
4. `#6004`: Given a visitor on Shop, when they search the directory or move between its pages, then only the directory is filtered or paged and the merch section stays as it is

Products are listed by kind (rashguards, shorts, t-shirts), then name. A
size is sold out when nothing is left beyond what unpaid checkouts hold; the
shop never shows stock counts or holds. A draft or hidden product's page says
"Product not found" with a link back to Shop. If the products cannot be
loaded, Shop shows the directory without the section and without an error.
Product photos are never cropped.

## User Story 6 — Organiser manages products and stock (P1)

The organiser signs in to `/admin/shop` with the existing organiser sign-in.

1. `#6013`: Given the organiser is signed in, when they save a product with name, kind, description, price and at least one size with its stock, and then add its photos, then it is stored as a draft that visitors cannot see. A draft may have no photo yet; publishing needs at least one (`#6014`)
2. `#6014`: Given a draft product, when the organiser publishes it, then visitors see it in the merch section; when the organiser hides it, then visitors no longer see or buy it, and orders already placed for it are unchanged
3. `#6015`: Given a product, when the organiser changes its price, then new baskets use the new price and orders already paid keep the price they paid
4. `#6016`: Given a product size, when the organiser sets or adjusts its stock, then the shop shows the new availability straight away
5. `#6017`: Given a person who is not the organiser, when they try to create, edit, publish, hide or restock a product, then they are refused

Rules:

- A product has a name (up to 80 characters), an address name (3–60 lowercase letters, digits and hyphens, not `admin` or `photo`), a kind, a description (up to 2,000 characters), a price between €1 and €1,000 including VAT, and one or more of the sizes XS to XXL with a stock count each.
- Photos are JPEG, PNG or WebP, up to 5 MB each and six per product, uploaded after the draft is saved. The organiser orders and removes them; the first is the one Shop shows. A photo no product uses any more is deleted.
- Publishing needs one to six photos and at least one size. A hidden product can be shown again. Only a draft can be deleted.
- Stock cannot be set below what unpaid checkouts hold of a size, and a size they hold cannot be removed; the organiser is told how many are held.
- An edit made from an old copy, after someone else saved or a checkout changed what is held, is refused: the organiser reloads and retries.
- Shop shows a change to stock, price or visibility within a minute, on every API replica.
- Every organiser change is recorded in the audit log.

An order keeps the price and delivery fee it was made with, whatever the
organiser changes later (`OrderIT`).

## User Story 7 — Shopper buys merch and pays online (P1)

User Story 3 in the design record and the STC overlay; numbered 7 here, after this file's own stories.

A shopper adds sizes to a basket, reviews the total with delivery, and pays as
a guest on Stripe's hosted page, the same provider BJJ Éire competitions use.

1. `#6005`: Given a product size in stock, when a shopper adds it to the basket, then the basket shows it with quantity, item price and running total, and the shopper can change the quantity or remove it
2. `#6006`: Given a basket, when the shopper goes to pay, then they see the full amount, items plus delivery, before paying, and are asked for the delivery details the order needs
3. `#6007`: Given a shopper paying for a basket, when the payment succeeds, then the order is confirmed, each size's stock goes down by the quantity bought, and a confirmation email is sent with items, amount paid and delivery details
4. `#6008`: Given a shopper paying for a basket, when the payment fails or is abandoned, then no order is confirmed, no money is taken, and the stock held for them is released
5. `#6009`: Given the last items of a size, when two shoppers try to buy them at the same moment, then only as many as are in stock are sold; the other shopper is told the size sold out and is not charged, or is refunded in full if a charge was taken
6. `#6010`: Given a basket that holds a size that has since sold out or a price that has since changed, when the shopper goes to pay, then they are told what changed before they pay
7. `#6011`: _Withdrawn 2026-11-29_ (ADR-0019, accounts User Story 2). An order is no longer read from a link with a key: every order mail links to the order in the account, which opens after signing in with the order's email (`#7008`, `#7009`, `#7018` in [accounts.md](accounts.md)).
8. `#6012`: Given a visitor with no account, when they buy merch, then they check out as a guest with their name and email, and are never asked to sign in or create an account

Rules:

- The basket is kept in this browser only, as the product, size and quantity of each line; it holds no prices. A line holds at most 10, and the basket at most 20, never more than can be bought. A basket icon in the navigation shows how many items it holds while merch is on.
- A line that sold out or went off sale is marked in the basket, and checkout waits until it is removed.
- Delivery is one flat fee per order, to the Republic of Ireland or Northern Ireland only (a Northern Ireland postcode starts BT). An Irish address may leave out the Eircode; one that is given must be valid. Until the organiser sets a fee, delivery is free.
- The checkout sends the prices and delivery fee the shopper saw. If any of them, or the availability, changed, nothing is held or charged: the shopper sees each change, the basket is updated, and they pay again. Right after a price change, another API replica can show the old price for up to 30 seconds, so a second try in that window can be told the same change again.
- Stock is held for 30 minutes while the shopper pays, and released if they do not finish. A guest can hold at most 3 unpaid orders at once, per email and per address they connect from; never more, even when several arrive at once.
- Only Stripe's signed message confirms an order, whether or not the shopper comes back to the site. Stripe returns the shopper to `/shop/checkout/complete?session_id=…`, which shows only the order number and whether payment is confirmed, asking every 2 seconds for up to a minute, then empties the basket. It offers "View your order", which leads to the account (`#7011`).
- A payment that arrives after the hold ended confirms the order if the stock is still there, and is otherwise refunded in full automatically, with a mail saying so.
- The confirmation mail lists the items, the delivery fee, the amount paid and the address. Every order mail (confirmation, dispatch, cancellation, refund) ends with "View your order" and a link to `/account/orders/{id}`; no mail carries a key ([ADR-0019](../../docs/adr/0019-one-account-orders-read-through-it.md), which superseded ADR-0018).
- A shopper signed in at checkout starts with their name and their account's email, which they cannot change there, and the order belongs to their account from creation (`#7006`, `#7007`). A guest checks out exactly as before.
- A waiting order can be returned to Stripe's page until its hold ends: from the basket in the tab that started it, or from the account's orders. After that the shopper starts again from the basket.
- If the confirmation mail cannot be sent, the order stays confirmed.

## User Story 8 — Organiser fulfils orders and refunds (P2)

User Story 5 in the design record and the STC overlay.

The organiser opens the Orders tab of `/admin/shop` with the organiser sign-in.

1. `#6018`: Given confirmed orders, when the organiser opens the orders list, then each order shows its date, items and sizes, amount paid, shopper's name, email and delivery details, and status, newest first, and the list can be filtered by status and exported
2. `#6019`: Given a confirmed order, when the organiser marks it dispatched (optionally with a tracking reference), then its status changes and the shopper is emailed
3. `#6020`: Given a confirmed order not yet dispatched, when the organiser cancels it with a refund, then the full amount goes back to the original payment method, the stock returns, the order shows as refunded, and the shopper is emailed
4. `#6021`: Given a refund the payment provider cannot complete, when it fails, then the order shows "refund pending" and the organiser is alerted to resolve it by hand

Rules:

- The list shows every order, newest first, unless filtered by status. An order Stripe has paid but no confirmation reached is marked, for the organiser to check in Stripe.
- The export is a CSV of every order the filter shows, one row each, named by today's Irish date. A value that a spreadsheet would run as a formula is escaped.
- A tracking reference is optional and up to 100 characters. Marking an order dispatched twice changes nothing.
- A refund is always the whole amount, delivery included, and goes back to the original payment method. The organiser confirms a warning first. A dispatched order can be refunded only after a second warning that its goods have left, and its stock does not come back; an order not yet sent gets its stock back.
- The shopper is emailed once the refund completes. Some refunds take a while at Stripe: until then the order shows the refund with Stripe.
- A refund Stripe cannot complete shows as "refund pending" and is alerted; the organiser resolves it by hand or retries it. A completed refund is never made twice.
- An unpaid or expired order cannot be refunded: nothing was taken. The exception is a payment that arrived after its hold ended and whose automatic refund Stripe refused: the list shows it as "Paid late" with "refund pending", and the organiser can retry the refund. Its stock was never taken, so none comes back.
- A refund saved but never sent to Stripe, after an interruption, is sent when the organiser asks again; it is never made twice.
- Merch sold at a gym's till (spec 010 slice S9, `#9251`, [gym.md](gym.md) User Story 8) is listed with the orders as channel `POS`: already handed over, with no address or email, and marked as sold at the front desk. In the CSV export its name, contact and address columns are blank. Its refund is refused here (`urn:bjjeire:desk-sale`); it is refunded from the member's billing.
- The list is paged.
- The Settings tab sets the flat delivery fee, between €0 and €50. It applies to orders made from then on; an order keeps the fee it was made with. A change saved from an old copy is refused and the organiser reloads.

## User Story 9 — Merch and the directory switch on and off apart (P1)

> Amended by spec 006: there is no directory. `#6026` reads "with merch off there is no Shop"; `#6027`'s directory clause and `#6028` are Withdrawn by spec 006 (2026-12-03); Shop is merch only (`#9007`).

1. `#6026`: Given merch is switched off, when a visitor uses the site, then Shop shows only the directory, and no merch section, basket, product page or merch admin screen can be reached
2. `#6027`: Given merch is switched on, when a visitor who only browses gyms, events, competitions or the store directory uses the site, then nothing they did before needs an account or has changed
3. `#6028`: Given the store directory is switched off and merch is on, when a visitor opens the site, then the Shop navigation entry and the Shop page are still there, showing only the merch section with no directory and no directory search

With merch off, every merch address (`/shop/products/:slug`, `/shop/basket`,
`/shop/checkout`, `/shop/checkout/complete`, `/admin/shop`, `/admin/shop/products/:id`)
lands on the default page with no product or order request, and the
navigation has no basket. With the directory off and merch on, Shop keeps
its heading and shows the merch section with no store request; an old
`/stores` link still reaches it, and when every other page is off the home
address lands there too. This deliberately differs from
Competitions (`#3015`), where the page goes away with its directory. If no
product is published then, Shop shows its heading and nothing else, with no
placeholder, as `#6003` asks.

## User Story 10 — Organiser sees a sales and stock dashboard (P2)

User Story 6 in the design record and the STC overlay.

The organiser opens the admin area's Sales tab, `/admin/shop/dashboard`, with the organiser sign-in. It is its own tab beside Shop, shown while merch is on ([admin.md](admin.md), `#8005`). It was the Dashboard tab at `/admin/dashboard` until spec 010 slice S5 gave that address to the gym's today screen ([insights.md](insights.md)); while `Dashboard` is off, `/admin/dashboard` still leads here.

1. `#6022`: Given orders over time, when the organiser picks a period (today, last 7 days, last 30 days, this year, or two dates), then the dashboard shows the number of paid orders, money taken, money refunded and net sales for that period, matching the orders list
2. `#6023`: Given orders in a period, when the organiser views the dashboard, then they see units sold and money taken per product and per size, best sellers first
3. `#6024`: Given products in stock, when the organiser views the dashboard, then they see the stock left for every product size, with sizes at or below the low-stock level (5 units) and sold-out sizes marked
4. `#6025`: Given a person who is not the organiser, when they try to open the orders list or the dashboard, then they are refused

Rules:

- Periods are whole Irish calendar days ending today, midnight to midnight in Irish time, summer time included. The dashboard opens on today. Two dates include both days and fall between 1 January 2000 and today; it asks for nothing until both are filled in, and says so when the first is after the second or a date falls outside that window.
- An order counts on the day it was paid, and its refund on the day the refund completed. A refund this week of an order paid last week counts as refunded this week, not as a sale, so the net can be negative.
- Money taken is what shoppers paid, delivery included. Money per product is what its lines sold for, delivery excluded, at the price each was sold at. Each currency is totalled on its own: cents in different currencies are not added together. A period in one currency keeps a single set of figures in that currency. A period with no sales stays in euros at zero.
- Best sellers are ordered by units, then money. A product is named as it is now, or by the name it was sold under once deleted. A period with no sales says so.
- Stock covers every size of every product, drafts and hidden ones included: what is left to sell, which is stock less what unpaid checkouts hold. Five or fewer is low; none is sold out.
- The figures are worked out fresh on each visit, never cached, so they match the orders list (FR-026).
- `GET /api/v1/order/admin/dashboard` needs the organiser sign-in: 401 without one, 403 for anyone else.
