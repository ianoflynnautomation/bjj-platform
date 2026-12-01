---
feature: admin
ssot: specs/features/admin.md
database: none (reads the competition, shop and account documents)
api_package: com.bjjeire.api.order (shop summary, refund filter), com.bjjeire.api.bjjeirecompetition (open-for-sign-up filter and count) and com.bjjeire.api.registration (competition summary and the sign-up list across competitions, because they count sign-ups); no admin package
spa: src/bjjeire-app/src/features/admin (frame, tabs, overview, sign-in gate), src/bjjeire-app/src/features/bjjeire-competition-admin, src/bjjeire-app/src/features/merch-admin
acceptance: bjjeire-tests/tests/features/admin/
status: living
---

# STC: Admin

**Requirements**: `bjjeire/requirements` · admin epic (`#8001`–`#8006`, provisional; the epic and issues do not exist yet)

## User intent

The organiser has one admin area at `/admin`: one organiser sign-in, an
overview of what needs doing, and a tab for each part they manage
(Competitions, Shop, and later Accounts and Dashboard), each only while its
feature flag is on. It exists while `BjjEireCompetitions` or `Merch` is on.
Account holders and visitors never see it. No API rule changes.

Narrative SSOT: [specs/features/admin.md](../../features/admin.md).

## Acceptance criteria

### `#8001` — One admin area while either feature is on (P1)

Given BJJ Éire competitions or merch is on,
When the organiser opens `/admin`,
Then they are asked for the organiser sign-in once and then see the admin area with a tab for each part that is on,
And with both off `/admin` and its tabs land on the default page and nothing is requested from the API.

**Owns**: T4 SPA route and page integration tests.
**Does not own**: the admin routes' authorization, unchanged and owned by the competition and shop overlays.

### `#8002` — A header "Admin" link for the signed-in organiser only (P1)

Given the organiser is signed in,
When they look at the site header on any page,
Then an "Admin" link leads to `/admin`,
And a visitor or an account holder never sees it.

**Owns**: T3 navigation unit test.

### `#8003` — The overview lists what needs doing (P1)

Given the organiser opens the admin area,
When the overview shows,
Then it shows counts of orders paid but not dispatched, refunds pending or failed, competitions open for sign-up and sign-ups awaiting payment, each linking to a list filtered to exactly what it counts,
And each count comes from its own feature's summary route (`GET /api/v1/order/admin/summary`, `GET /api/v1/bjjeire-competition/admin/summary`), a part that is off contributes no count, a zero still shows, and a count that fails to load does not hide the others.

**Owns**: T2 ITs for each summary route (the counts against seeded states, writer scope only) and for each new list filter; T4 overview page integration test (counts, links, a failed count, a part switched off).

### `#8004` — One sign-in for every tab; today's addresses keep working (P1)

Given the organiser has signed in to the admin area,
When they move between admin tabs,
Then they are not asked to sign in again.

Given the organiser is still signed in to Microsoft but the page is fresh (a bookmark, a reload, a new browser tab),
When they open `/admin`, `/admin/competitions`, `/admin/shop` or a detail page under them,
Then that page opens without the sign-in; and where Microsoft cannot confirm the session silently, it asks once and then opens that page.

Given the organiser signs out from the admin area,
Then every admin tab asks for the sign-in again,
And no silent check signs them back in, in any tab of that browser, even when Microsoft did not confirm the sign-out,
And when Microsoft did not confirm it, the admin area says so.

The token stays in memory (`.claude/rules/security-frontend.md`); the silent check is MSAL's `ssoSilent` against the Entra session.

**Owns**: T4 SPA integration test.

### `#8005` — Tabs follow their feature flags (P1)

Given the admin area,
When the organiser looks at its tabs,
Then Competitions shows only with `BjjEireCompetitions`, Shop only with `Merch`, Accounts only with either once the account tools exist, and Dashboard only with `Merch` once the dashboard exists,
And an absent tab's address lands on the default page.

**Owns**: T4 SPA integration test (each flag combination).

### `#8006` — Only the organiser opens the admin area (P1)

Given a visitor or an account holder,
When they open `/admin` or any admin tab,
Then they see only the organiser sign-in and no admin data,
And an account holder's sign-in never opens it.

**Owns**: T4 SPA integration test; the API half is the existing writer-scope rules (competition and shop overlays) plus a T2 IT that both summary routes refuse anonymous, account and reader callers.

## Executable contract

[contract.yaml](contract.yaml) (the admin area's SPA routes; its API routes are in the shop and competitions overlays). Test map: [traceability.md](traceability.md).
