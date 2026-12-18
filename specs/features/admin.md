# Feature: Admin

**Status**: Living. User Story 1 (`#8001`–`#8006`) is built: the overview, the Competitions and Shop tabs, the header link, the per-feature summary routes and the list filters. The sales dashboard tab shipped with the shop dashboard, [shop.md](shop.md) User Story 10. Spec 010 slice S5 (2026-12-17) renamed it Sales and moved it to `/admin/shop/dashboard`, because `/admin/dashboard` became the gym's today screen ([insights.md](insights.md)). The Accounts tab (`/admin/accounts`, while either part is on) shipped with accounts User Story 7.
**Database**: none of its own. It reads what the competition, shop and account features already store.
**API**: the organiser routes the features already serve: `/api/v1/competition/admin/**`, `/api/v1/product/admin/**`, `/api/v1/order/admin/**`, and `/api/v1/account/admin/**` (accounts User Story 7). New with this feature: one organiser-only summary route per feature, `GET /api/v1/order/admin/summary` and `GET /api/v1/competition/admin/summary`, filters on the existing admin lists (`refundStatus` on the orders, `openForSignUp` on the competitions) and `GET /api/v1/competition/admin/registration?status=AWAITING_PAYMENT`, the sign-ups across competitions, so each count links to exactly what it counts (§ Decisions).
**SPA**: routes `/admin` (overview), `/admin/competitions` (and `/admin/competitions/awaiting-payment`, the sign-ups awaiting payment), `/admin/shop`, `/admin/accounts` (accounts User Story 7), and the detail pages already under them
**Feature flags**: none of its own. It exists while `Competitions` **or** `Merch` is on, both fail-closed. Each section follows its feature's flag.
**Sign-in**: the existing organiser sign-in (workforce tenant, writer scope; local sign-in under the `local` profile, ADR-0014). Unchanged.
**Acceptance**: `bjjeire-tests/specs/features/admin.md` (scenarios written; not yet automated)
**Requirements**: `bjjeire/requirements` · admin epic (`#8001`–`#8006`, provisional). Overlay: [specs/stc/admin/](../stc/admin/spec.md)

The organiser, the one BJJ Éire admin, today reaches each admin screen on its
own: competitions at `/admin/competitions`, the shop at `/admin/shop`, each
asking for the organiser sign-in and none linked from the site. This feature
gives the organiser one admin area, the way account holders now have one
account: one entry point, one overview of what needs doing, and a tab for
each part of the site they manage.

## Relationship to existing specs

- [competitions.md](competitions.md) User Story BE1 ("Organiser screens") and BE4: the competition admin screens become the Competitions tab. What they do is unchanged.
- [shop.md](shop.md) User Stories 6 and 8: the shop admin (products, stock, orders, refunds, delivery fee) becomes the Shop tab. What it does is unchanged. The sales dashboard (shop design record User Story 6, `#6022`–`#6025`; [shop.md](shop.md) User Story 10) is its own tab, Sales, at `/admin/shop/dashboard` (it was Dashboard at `/admin/dashboard` until spec 010 slice S5).
- [accounts.md](accounts.md) User Story 7 (`#7030`–`#7032`): the organiser's account tools are the Accounts tab.
- [shop.md](shop.md) User Story 8 and [competitions.md](competitions.md) BE1 and BE4 also gain list filters, so a count can link to a list holding exactly what it counts: the organiser's orders by refund state, competitions open for sign-up, and sign-ups awaiting payment across competitions.
- No API rule changes. The new routes sit under the existing admin patterns, so the writer authority and each feature's flag gate already cover them (constitution principle V).

## User Story 1 — One admin area for everything the organiser manages (P1)

The organiser signs in once and sees one admin area. It opens on an overview of
what needs their attention, and has a tab for each part of the site they
manage that is switched on.

**Independent Test**: with both features on, sign in as the organiser from any
page and follow the header's "Admin" link: the overview shows counts that need
action, and the Competitions and Shop tabs each open today's screens without a
second sign-in. Switch merch off: the Shop tab and its counts are gone. Sign out
from the admin area: every admin page asks for the sign-in again.

**Acceptance Scenarios**:

1. Given BJJ Éire competitions or merch is on, when the organiser opens `/admin`, then they are asked for the organiser sign-in once, and after it they see the admin area with a tab for each part they manage that is switched on; and with both off there is no admin area, `/admin` and its tabs land on the default page, and nothing is requested from the API (`#8001`)
2. Given the organiser is signed in, when they look at the site header on any page, then they see an "Admin" link to `/admin`; and a visitor, or an account holder signed in to their own account, never sees it (`#8002`)
3. Given the organiser opens the admin area, when the overview shows, then it lists what needs doing, each as a count that links to the place to act on it: orders paid but not yet dispatched, refunds pending or failed, competitions open for sign-up, and sign-ups awaiting payment; a part that is switched off contributes no count; and a count of zero still shows, as nothing to do (`#8003`)
4. Given the organiser has signed in to the admin area, when they move between the overview and any admin tab, then they are not asked to sign in again; when they open a link or bookmark to `/admin`, `/admin/competitions`, `/admin/shop` or a detail page under them in a fresh page, then it opens that page without the sign-in while Microsoft still holds their session and the browser lets the site check it silently, and otherwise after one sign-in; and signing out from the admin area signs them out of every admin tab and is not undone by that silent check (`#8004`)
5. Given the admin area, when the organiser looks at its tabs, then Competitions shows only while BJJ Éire competitions are on, Shop only while merch is on, Accounts only while either is on, and Sales only while merch is on; and a tab whose part is off, or not built yet, is absent, and its address lands on the default page (`#8005`)
6. Given a visitor, or an account holder signed in to their own account, when they open `/admin` or any admin tab, then they see only the organiser sign-in and no admin data; and an account holder's sign-in never opens the admin area (`#8006`)

How it behaves:

- **Addresses.** `/admin` is the overview. The tabs keep today's addresses, so existing links and bookmarks work: `/admin/competitions` (and `/admin/competitions/:id`), `/admin/shop` (and `/admin/shop/products/:id`, with its own Products and Orders tabs inside it, unchanged), `/admin/accounts`, and `/admin/shop/dashboard` for the sales dashboard. `/admin/dashboard` was the sales dashboard until spec 010 slice S5 and is now the gym's today screen ([insights.md](insights.md)); while the `Dashboard` feature is off and merch is on, it still leads to the sales dashboard, so old bookmarks keep working. Detail pages sit under their tab, and the tab bar shows which part is open.
- **Sign-in.** One organiser sign-in serves the whole area. The organiser's token is kept in the page's memory only, never in browser storage, so a reload, a bookmark or a new browser tab is a fresh page: the admin area then asks Microsoft, without showing anything, whether the organiser is still signed in there, and shows the sign-in only when it cannot tell (no Microsoft session, or a browser that blocks the check's cookies). After the organiser signs out it does not ask, in any tab of that browser, so signing out sticks; if Microsoft does not confirm the sign-out (its window closed early), the admin area still signs them out and says Microsoft did not confirm it. A browser tab already showing an admin page keeps its session until it is reloaded. Local sign-in (ADR-0014) keeps its development token for the browser tab. The admin area keeps the account holder's sign-in and the organiser's apart: neither opens the other's pages (ADR-0012).
- **Header link.** The "Admin" link appears only in a browser where the organiser is signed in, beside the account entry point, and is never shown to visitors. It is the admin area's only entry from the site. On phones and tablets, where the bar has no room for it, it is in the menu instead, like the basket; the bar never overlaps or scrolls sideways because of it, down to 320px (on the narrowest phones the theme switch moves into the menu too).
- **Overview counts.** Each count says what it is and leads to a list filtered to exactly what it counts, where the organiser acts on it. The overview asks each switched-on feature for its own counts, in parallel; a count that cannot be loaded says so and does not hide the others.
- **Themes and phones.** The admin area and its tab bar work in the light and dark themes and at phone width, as the account area does.
- **Out of scope.** No new admin abilities: every tab does what its screen does today. No activity log or history view. No admin screens for the directory (gyms, events, competitions listing, stores), which stays seeded and read-only. No second organiser, roles or permissions. No change to any API rule. No placeholder tab for a part that is not built yet.

## Requirements

- **FR-001**: The site MUST offer one admin area for the organiser, reachable while BJJ Éire competitions or merch is on and unreachable while both are off.
- **FR-002**: The admin area MUST need only the existing organiser sign-in, asked for once for the whole area.
- **FR-003**: The admin area MUST open on an overview of what needs doing, with each count linking to where the organiser acts on it.
- **FR-004**: The admin area MUST show one tab per part the organiser manages, each only while its part is on and built.
- **FR-005**: Today's admin addresses MUST keep working as the tabs' addresses.
- **FR-006**: Only the organiser MAY see the admin area or its header link. An account holder's sign-in MUST NOT open it.
- **FR-007**: The admin area MUST NOT add abilities the admin screens do not have today, or change any API rule.
- **FR-008**: Each feature MUST count its own items for the overview, and its admin list MUST filter to exactly the items a count counts.

## Assumptions

- There is one organiser and one organiser sign-in, as today.
- The competition and shop admin screens keep their own internal layout; only the frame around them (tab bar, header link, overview) is new.
- The overview's counts come from data the features already hold; no new stored data.

## Decisions

Agreed with the owner on 2026-11-29. The site is not live, so neither choice is shaped by a migration or a release date.

1. **Each feature counts its own items** (resolves the first open question). There is one organiser-only summary route per feature, not one for the whole admin area:
   - `GET /api/v1/order/admin/summary`: orders paid but not yet dispatched, and refunds pending or failed;
   - `GET /api/v1/competition/admin/summary`: competitions open for sign-up, and sign-ups awaiting payment.

   The overview calls the summaries of the parts that are on, in parallel. Each count is a database count, not a list loaded and counted in the browser; the build checks each against `config/MongoIndexInitializer` and adds an index where one is missing.
   - **Why:** package-by-feature (ADR-0001) keeps each feature's data and rules in its own package; an admin package reading every feature's collections would couple them. Each feature's flag gate already hides its summary while it is off, so no flag check is repeated. Separate requests let one count fail without hiding the others (`#8003`).
   - **Rejected:** one combined summary route (cross-feature coupling, re-implemented flag checks, all-or-nothing failure); counting in the browser by loading the lists (slow, and wrong past one page).
2. **Every count links to a list filtered to exactly what it counts.** The organiser's orders list gains a refund-state filter, the competitions list a filter for open for sign-up, and a list of sign-ups awaiting payment across competitions is added. These are built with this feature.
   - As built: `refundStatus` filters the orders CSV export the same way as the list, so an export matches what is shown; `openForSignUp=false` lists every competition not open, the complement of the count. Neither is a new ability: both narrow a list the organiser already has.
   - **Rejected:** counts that link to an unfiltered list, which leaves the organiser to search by hand.
3. **The admin frame is built first; later admin screens are built straight into it** (resolves the second open question). The Accounts tab ships with accounts User Story 7, which keeps its order after User Stories 3, 4 and 5, because the organiser's deletion reuses the self-service path. The Dashboard tab ships with the shop dashboard's own story, which still needs its own decisions (periods, figures, export). Neither gets a placeholder tab before then.
   - As built (2026-12-02): the dashboard was first built as a fourth tab inside the Shop admin, against this decision, and moved to the admin area's Dashboard tab before it merged; the owner confirmed the move.
   - **Rejected:** building the account tools or the dashboard as standalone pages and moving them in later (rework); "coming soon" tabs (dead interface that needs its own tests).

## Open questions

None.
