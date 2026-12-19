# Quickstart: validating 010

Run checks in the dev container; the local stack runs with `docker compose`, rebuilt from the branch. Test names are planned; each slice creates its own. Shapes are in [contracts/api-changes.md](contracts/api-changes.md) and [data-model.md](data-model.md). Every slice also runs:

```bash
mvn -pl src/bjjeire-api verify
cd src/bjjeire-app && npm run lint && npm run typecheck && npm test && npm run test:integration
```

Entitlements come from `BJJPLATFORM_ENTITLEMENTS` in the local `.env` until the control plane exists (research R2). For local runs, set it to every feature.

## S1: feature switches

```bash
curl -s localhost:8080/api/v1/featureflag | jq '{Gym,Booking,Dashboard}'     # all false on a fresh tenant
```

1. As the owner, open `/admin/features`, apply **Essentials**, confirm the change list. `Gym`, `Attendance`, `BeltTracking`, `Dashboard` become true; `Booking` stays false (`#9201`).
2. `curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/booking/admin` → 404 (feature off).
3. Remove `Booking` from the entitlement and restart: switching it on answers 409 `feature-not-entitled` (`#9202`).
4. Switch Booking on for one location only: `/api/v1/featureflag/locations` shows it true there and false elsewhere (`#9206`). A second API process sees the change within 60 seconds (FR-008).
5. Sign in as a manager: `/admin/features` is refused (`#9205`).

## S2: members, plans, timetable

Create a monthly plan with Billing off, add a member and record a cash payment: the member is active and listed unpaid until the payment (`#9210`). Add a class; sessions appear for 8 weeks on `/api/v1/timetable`.

## S3: check-in, kiosk, access

1. Pair a kiosk at `/kiosk`. Check a member in by code: one attendance record. Check in again: still one (`#9220`).
2. In devtools set the kiosk offline, check in three members, go online: three records, no duplicates, the offline banner cleared (`#9223`).
3. Give a plan open-mat hours only. Its member is refused outside them with the reason, and both events show on `/admin/access-log` (`#9261`, `#9262`).

## S4: belts

Set the blue-belt first stripe to 30 classes. Seed 30 attendances for a member: they appear on readiness with "30 of 30 classes" (`#9231`). Promote: the member's `/m/progress` shows the stripe and date. Check them in at a second location: same rank (`#9235`).

## S5: dashboard

With seeded data, open `/admin/dashboard`: every figure's drill-down list has the same count (`#9281`). As a coach: no money figures (`#9282`). Switch Booking off: its figures disappear without an error (`#9283`).

## S6: billing

Use Stripe test mode on a connected test account (the slice 6 quickstart from spec 007).

1. Join online as a parent with two children, paying by card `4242…`: one invoice, three members, one receipt (`#9212`).
2. Join with SEPA test IBAN `DE89370400440532013000`: payment `pending`, then `succeeded` when the event arrives.
3. Use card `4000 0000 0000 0341` (attaches, then fails): run the billing sweep through the retry days with a fixed clock; the membership becomes `pastDue`, and the member and owner get the mails (`#9214`).
4. `grep -r "com.stripe" src/bjjeire-api/src/main/java/com/bjjeire/api/{membership,booking,pos,metrics,report,forecast}` finds nothing: only the Stripe adapter imports Stripe (FR-018, enforced by a T1 architecture test that scans package imports; no new test library is needed).

## S7: booking

Set a class to capacity 2. Two members book; a third is waitlisted; one cancels; the third is moved in and mailed (`#9240`, `#9241`). Book a trial from `/trial` as a visitor: it shows on the class list (`#9244`). Members book on `/m/bookings`; staff see class lists, rules and private-lesson times on `/admin/bookings`. Set the late rule to a fee and cancel inside the window: with Billing on, the fee is an open invoice line (`#9242`). Run the booking sweep after a class ends: a booked member who did not check in is a no-show (`#9222`).

## S8: members' app

Open the site on a phone emulator: the install prompt shows the organisation name and icon. Install, sign in, allow notifications, book a class: a push arrives. In a browser without push support, the settings page says notifications come by email (`#9270`, `#9272`).

## S9: point of sale

With a Stripe simulated Terminal reader, sell a drop-in and a merch product: stock drops by one, the sale appears with shop orders, and the receipt is mailed (`#9250`–`#9252`). Close the till day with a counted cash figure (`#9253`).

As built: turn on Gym, Billing and Point of sale at the location. Pair the simulated reader at `/admin/till` by its `tmr_…` id from the organisation's Stripe test account (the reader is registered there first). A reader sale completes only when Stripe's `payment_intent.succeeded` reaches the tenant through the control plane's Connect door; without the control plane running locally, take cash. The till day opens with the first sale; close it as an owner or manager with the float and the cash counted.

## S10: reports and attendance analytics

Seed 12 weeks of attendance and billing. The retention report's figures match a hand count from the seed. Export it: the CSV opens in a spreadsheet app with accented names intact. The peak-hours view shows the seeded peak; the seeded quarter-full class is listed as running empty (`#9300`, `#9301`).

## S11: forecast

Turn on Billing and Revenue forecasting. Seed 12 months of billing with known rates. `/admin/forecast` shows each month to 31 December with a range and what it is based on (`#9310`). SC-006 itself is T1 (`ForecastMathsTest`, fixed seed): after a year of billing, the next three months land in the range 83 % of the time over 200 simulated gyms. As the owner, set the financial year end to the last day of this month: the forecast runs a year further, and the months after this one are marked next year. With 2 months of history, the uncertain notice shows and the range collapses to the renewals (`#9311`). Try a 10 % price rise and a new location: the changed figures show beside the base, and no invoice, membership or plan changes (`#9312`). As a coach, the Forecast tab is absent and the route is refused.

## S12: member insights

Seed a member falling from three classes a week to none: labelled drifting with the reason. Seed a 16-year-old the same way: not labelled (`#9322`). Opt a member out from `/m/settings`: after the next nightly run, staff see "opted out" only (`#9324`).

## S13: agents

With the AI foundation running against the provider's test endpoint:

1. As front desk, ask the attendance agent to check in a member and sell a drop-in: two proposals, nothing changed until confirmed, both in the AI activity log (`#9330`, `#9331`).
2. Ask the reporting agent "how many members joined in March and are still here?": the figure equals the retention report's (`#9292`). As a coach, ask about revenue: refused (`#9293`).
3. Switch the agent off: the feature keeps working (`#9332`). `/admin/ai-usage` shows use per feature (`#9333`).
4. Run the acceptance suite with the AI provider unreachable: green (SC-010).
