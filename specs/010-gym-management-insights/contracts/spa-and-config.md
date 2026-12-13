# Contract: SPA, runtime config and the members' app in 010

## Runtime config (`/config.json`, ADR-0026)

Additive keys. No secret.

| Key | Slice | Meaning |
|---|---|---|
| `app.shortName` | S8 | Home-screen name, defaults to the organisation name cut to 12 characters |
| `app.themeColour` | S8 | Manifest theme colour, from the organisation's brand setting or the neutral default (ADR-0031) |
| `app.icons` | S8 | Icon URLs derived from the logo (192, 512, maskable) |
| `push.vapidPublicKey` | S8 | Public key for Web Push. The private key stays in Key Vault |

`/manifest.webmanifest` is rendered by the web image from these keys at start-up, as `/config.json` is.

## Feature flags in the SPA

- The flag catalogue (`src/features/feature-flags/`) gains the new keys. Each flag's routes are wrapped as today, so an off feature's pages redirect as the existing flags do.
- A new hook reads `/api/v1/featureflag/locations` and answers "is this on at location X". Member pages and the timetable use it to show or hide booking per location (`#9206`).
- Flags are refetched on window focus and every 60 seconds (FR-008).

## New staff pages (`/admin/…`)

| Route | Feature | Slice |
|---|---|---|
| `/admin/features` | switches and presets | S1 |
| `/admin/members`, `/admin/members/:id` | Gym | S2 |
| `/admin/plans` | Gym | S2 |
| `/admin/timetable` | Gym | S2 |
| `/admin/attendance`, `/admin/access-log` | Attendance, FacilityAccess | S3 |
| `/kiosk` (paired device, full screen, offline) | Attendance | S3 |
| `/admin/belts`, `/admin/belts/readiness` | BeltTracking | S4 |
| `/admin/dashboard` (today screen; the merch dashboard moves to `/admin/shop/dashboard`) | Dashboard | S5 |
| `/admin/billing` | Billing | S6 |
| `/admin/bookings` | Booking | S7 |
| `/admin/till` | PointOfSale | S9 |
| `/admin/reports`, `/admin/attendance-analytics` | Reporting, AttendanceAnalytics | S10 |
| `/admin/forecast` | RevenueForecasting | S11 |
| `/admin/member-insights` | MemberInsights | S12 |
| `/admin/ai-usage` | agents | S13 |

Moving the merch dashboard is a route change inside the SPA only; the old path redirects. `bjjeire-tests` updates its page object in the same release.

## Members' pages (phone-first, `/m/…`)

| Route | Feature |
|---|---|
| `/join` | Gym (+ Billing for online payment) |
| `/trial` | Booking |
| `/m` (home: today, next booking, check-in code) | Gym |
| `/m/timetable`, `/m/bookings` | Gym, Booking |
| `/m/progress` | BeltTracking |
| `/m/membership`, `/m/billing`, `/m/family` | Gym, Billing |
| `/m/settings` (notifications, insights opt-out) | MemberApp, MemberInsights |

## Copy and test ids

All copy goes in `src/config/content/` files per feature (`gym.ts`, `insights.ts`, `kiosk.ts`, `memberApp.ts`); test ids in `src/constants/gymDataTestIds.ts`, `insightsDataTestIds.ts`, `kioskDataTestIds.ts` (ADR-0008). Charts follow the dataviz rules and both themes (ADR-0031).

## Service worker

- Caches the app shell and, for a signed-in member, the timetable for 7 days ahead, bookings and membership summary, for offline reading.
- The kiosk route uses its own cache and IndexedDB queue (research R7).
- Never caches staff admin API responses (spec 007 cache rules).
