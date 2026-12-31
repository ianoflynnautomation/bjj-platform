---
feature: gym
ssot: specs/features/gym.md (members, plans, timetable, check-in, access, belts, billing, booking, the till and the members' app). Later slices stay in the design record specs/010-gym-management-insights/spec.md until they ship
database: member, payer, membership-plan, membership, class, class-session, payment, invoice, refund, discount, billing-settings, attendance, check-in-point, access-event, member-code, access-settings, belt-system, rank-requirement, curriculum-item, member-rank, promotion, curriculum-sign-off, booking, booking-rules, private-slot, sale, till-day, pos-item, push-subscription, notification-preference, member-app-delivery (specs/database-contracts/). Later collections stay in data-model.md
api_package: com.bjjeire.api.member, membership, timetable, attendance, access, belt, billing, booking, pos, memberapp. Later packages stay in plan.md
spa: src/bjjeire-app/src/features/gym, kiosk, attendance, access, billing, booking, pos, member-app
acceptance: bjjeire-tests/specs/features/gym.md (#9210–#9213, #9220, #9221, #9230–#9233, #9235, #9240–#9244, #9250, #9252, #9260, #9261, #9270, #9273 planned)
status: S8 and S9 built; S13 planned
---

# STC: Gym

**Requirements**: `bjjeire/requirements` · platform epic, spec 010 Gym module (`#9210`–`#9273`, and the agents `#9330`–`#9333`; provisional: the epic and issues do not exist yet)

## User intent

An organisation runs its gym day to day: members and plans, a timetable,
check-in and access, belts, billing, booking, front-desk sales and an
installable members' app. Each part is a feature the owner switches on for every
location or for chosen ones (ADR-0032, proposed). Agents in each feature work
as the person and change nothing until that person confirms.

Design record: [specs/010-gym-management-insights/spec.md](../../010-gym-management-insights/spec.md).
The living spec, [specs/features/gym.md](../../features/gym.md), holds slices S2, S3, S4, S6, S7 and S9.
Each later section moves there when its slice ships. The features page (`#9200`–`#9206`) is
in the platform overlay from slice S1. Insights is in [../insights/](../insights/spec.md).

**Owns** names the tier planned in `tasks.md`. "T6" means a journey is also
planned in `bjjeire-tests`. "AI safety" is the umbrella's PR-gating AI test set
(ADR-0030, still to be written).

## Acceptance criteria

### Members and plans (slice S2, flag `Gym`)

### `#9210` — Members and plans without online billing (P1)

Given Billing is off,
When staff add a member on a plan,
Then the member is active, payments are recorded by hand (paid, unpaid, method), and no card is asked for.

**Owns**: T2 IT `MemberManualPaymentIT` (member, plan, manual payment, unpaid list, no processor call). T6 journey. The staff pages are exercised by `src/bjjeire-app/src/pages/__tests__/admin-gym-pages.integration.test.tsx` and do not own this issue.

### Billing (slice S6, flag `Billing`, ADR-0033 proposed)

### `#9211` — A member joins online and is charged each period (P1)

Given Billing is on,
When a member joins online,
Then they choose a plan, sign the waiver, choose a payment method the organisation accepts, and are charged each period until they cancel (umbrella `#9041`).

**Owns**: T2 IT `BillingJoinIT` (the processor behind the `PaymentProcessor` port, recorded in tests; the first charge waits for the saved method, and only the re-read `payment_intent.succeeded` pays the invoice; renewals until cancelled). `BillingMethodsIT` covers the methods a location accepts. T1 `StripeProcessorTest` and `StripeLedgerEventsTest` cover the Stripe request and event mapping. T4 `billing.integration.test.tsx` covers the `/join` form. T6 journey up to the processor.

### `#9212` — A parent pays for a family (P1)

Given a parent pays for a family,
When they join with two children,
Then each child is a member with their own attendance and belts, the parent receives one charge and one receipt per period, and the parent manages the children's bookings.

**Owns**: T2 IT `BillingFamilyIT` (one payer, one invoice with a line per child, one charge, one receipt, `/me/family` and `/me/billing`). T4 `billing.integration.test.tsx` covers adding children on `/join`. Managing the children's bookings waits for Booking (slice S7). T6 journey.

### `#9213` — Discounts (P1)

Given an owner creates a discount (a percentage or an amount, for some periods or for good),
When a member joins with it or staff apply it,
Then the charge reflects it and the receipt shows it. The receipt and the billing page list the membership at its price before the discount, then the discount, so the lines add up to the total.

**Owns**: T2 IT `BillingDiscountIT` (a code at joining for two periods; an amount applied by staff for good). T1 `InvoiceMathsTest` covers the rounding, stacking and tax arithmetic, and `BillingMailTest` the receipt's lines. T4 `billing.integration.test.tsx` covers the code on `/join` and adding a discount on `/admin/billing`. T6 journey.

### `#9214` — A failed renewal becomes past due (P1)

Given a renewal fails,
When the organisation's retry schedule runs out,
Then the member is past due, the member and the owner are told, and access follows the owner's past-due policy (umbrella `#9042`).

**Owns**: T2 IT `BillingRunIT` with a fixed clock (two concurrent runs raise one invoice; retries on days 1, 3, 5 and 7; past due with mail to the payer and the owner; the confirmation link when the bank asks for authentication; an invoice with no saved method waits). `BillingPayNowIT` covers paying on the hosted page with the run kept off the invoice. T1 `RetryScheduleTest` covers the schedule, and `AccessRulesTest` the grace counted from `pastDueSince`. No T6.

### `#9215` — A member's billing history (P1)

Given Billing is on,
When an owner opens a member's billing,
Then they see every invoice, payment, refund, discount and failed attempt, and can refund under their role (umbrella FR-022, spec 007 roles). Once an invoice is paid, the charge attempt that paid it reads as paid, not as processing.

**Owns**: T2 IT `BillingHistoryIT` (history, `REFUND`, `MONEY_FIGURES`). `BillingLedgerIT` covers hand payments in the same history. T4 `billing.integration.test.tsx` covers the member page's history and refund, and `/m/billing`. No T6.

### Check-in and attendance (slice S3, flag `Attendance`)

### `#9220` — One attendance however someone checks in (P1)

Given a class on the timetable,
When a member checks in by tablet, code or app, or a coach marks them on the roll,
Then one attendance is recorded for that member and class, however many times they check in.

**Owns**: T2 IT `CheckInIT` (four methods, one record, repeated `opId` is a no-op, the class named on each row, one member's history, and the tablet token can only check in). T4 `kiosk-page.integration.test.tsx` and `admin-gym-pages.integration.test.tsx`. T6 journey. The rotating-code window is T1 `RotatingCodesTest` and does not own this issue.

### `#9221` — Refused check-in and staff override (P1)

Given a member whose membership does not cover this location or class, or is past due under a refusing policy,
When they check in,
Then they are refused with the reason, and staff can override with a recorded reason (umbrella FR-047).

**Owns**: T2 IT `CheckInIT` (each refusal reason; override needs a reason; the refusals staff can still override). T4 `kiosk-page.integration.test.tsx`. T6 journey.

### `#9222` — No-shows (P1)

Given a member booked a class (Booking on),
When the class ends without their check-in,
Then they are recorded as a no-show.

**Owns**: T2 IT `NoShowIT` (a booked member without a check-in becomes a no-show when the class ends; a cancelled class records none). Built in slice S7 because it needs bookings. No T6.

### `#9223` — The tablet keeps working offline (P1)

Given the front-desk tablet loses its connection,
When members keep checking in,
Then check-ins are kept on the tablet and recorded without duplicates when it reconnects, and the tablet shows it is offline.

**Owns**: T4 SPA integration `kiosk-page.integration.test.tsx` (kiosk queue, offline banner, one sync on reconnect). The server's idempotency is `#9220`'s T2. No T6.

### Belt tracking (slice S4, flag `BeltTracking`)

### `#9230` — Belt systems for the organisation (P2)

Given an owner,
When they set up the organisation's belt systems,
Then they can use the adult and children's systems as provided, or edit names, colours, stripe counts and order, and choose which systems each location uses.

**Owns**: T2 IT `BeltSystemIT` (defaults written once, stale version 409, a held rank cannot be removed, the role matrix, 404 with the flag off). The owner's page is checked in T4 `admin-belts.integration.test.tsx`. T6 journey.

### `#9231` — The readiness list (P2)

Given requirements for the next stripe or belt,
When a member meets them,
Then they appear on the coach's readiness list with what they met. Nothing is awarded until a coach records it (umbrella FR-081).

**Owns**: T1 `ReadinessTest` (readiness rules with met and missing lists). `PromotionIT` checks that nothing is awarded without a staff caller, and T4 `admin-belts.integration.test.tsx` checks the list and the confirm step. T6 journey.

### `#9232` — A coach records a promotion (P2)

Given a coach,
When they record a promotion,
Then it shows on the member's profile with the date and the coach, and the member is told.

**Owns**: T2 IT `PromotionIT` (the mail, a duplicate at the same moment answering 409 `urn:bjjeire:promotion-exists`, a correction that supersedes once). T4 `admin-belts.integration.test.tsx` checks the profile shows the date and the coach. T6 journey.

### `#9233` — A member's progress (P2)

Given a member,
When they open their progress,
Then they see their rank, their promotion history, and what is left for the next stripe where requirements are set.

**Owns**: T4 SPA integration `member-progress-page.integration.test.tsx`. The served `/api/v1/me/progress` is checked in `PromotionIT`. T6 journey.

### `#9234` — Imported ranks keep their dates (P2)

Given a member imported from another system with a belt and a promotion date,
When the import is confirmed,
Then their rank and history are kept and time at rank counts from that date.

**Owns**: T2 IT `PromotionIT`. No T6.

### `#9235` — One rank across locations (P2)

Given a member promoted at one location,
When they train at another location of the same organisation,
Then they hold the same rank there, and their time at rank and classes at every location count towards the next stripe.

**Owns**: T2 IT `PromotionIT` (classes at both locations count; a location that stops using a system hides it and refuses promotions there, and keeps the data). T6 journey.

### Booking (slice S7, flag `Booking`)

### `#9240` — Booking a place, and the waitlist (P2)

Given a class with a capacity,
When a member books it,
Then they hold a place, and when it is full they can join the waitlist.

**Owns**: T2 IT `BookingIT` (concurrent bookings for the last place: exactly one wins, the other gets 409 `urn:bjjeire:session-full` with the waitlist offered). T4 `booking.integration.test.tsx` for the member's waitlist offer. T6 journey.

### `#9241` — The waitlist moves up (P2)

Given a waitlist,
When a booked member cancels,
Then the first person waiting is moved in and told, before the owner's cut-off before class.

**Owns**: T2 IT `BookingIT` (moved in and mailed before the cut-off; left alone after it). T6 journey.

### `#9242` — Late cancellation and no-show rules (P2)

Given an owner's cancellation window,
When a member cancels late or doesn't show,
Then the owner's rule applies (counted as attended for a class pack, a fee, or nothing), and the member was told the rule when booking.

**Owns**: T1 `LateRulesTest` (rules `none`, `useCredit`, `fee`). `NoShowIT` checks the fee reaches the ledger with Billing on and is recorded to collect by hand with it off. T6 journey for the rule shown at booking.

### `#9243` — Private lessons (P2)

Given a coach's private-lesson times,
When a member books one and pays (Billing on) or is marked to pay (Billing off),
Then the time is held, and the coach and member are told.

**Owns**: T2 IT `PrivateLessonIT` (held and both mailed; invoiced through Billing when on; a coach manages only their own times). T6 journey.

### `#9244` — Trial classes (P2)

Given a visitor on the gym's public page,
When they book a trial class with their name and email,
Then they get a confirmation, staff see the trial on the class list, and the visitor is offered membership after the class.

**Owns**: T2 IT `TrialIT` (trial limit, the trial on the class list, one follow-up after the class, conversion on joining). The rate limit is the global `RateLimitFilter`, as for joining (#9211); no booking-specific limit. T6 journey.

### Point of sale (slice S9, flag `PointOfSale`)

### `#9250` — A sale at the desk (P3)

Given front desk with Point of sale on,
When they add items (drop-in, class pack, membership, merch product, other item) to a sale,
Then they see the total with tax and take payment by card in person or record it as cash.

**Owns**: T2 IT `PosSaleIT` (totals with tax per line; a reader payment completes only after the event forwarded through the Connect door is read back; a declined card reopens the sale to retry, take cash or cancel; cancelling a sale waiting on the reader cancels the reader first and is 409 once the card was taken; a plan with no member (`MEMBER_REQUIRED`), too much stock (`urn:bjjeire:out-of-stock`) and a member of another location (403 `location`) refused; a coach 403; flag off 404). T1 `StripeProcessorTest` checks the card-present request on the connected account. T4 `pos.integration.test.tsx` for the till. T6 journey with cash.

### `#9251` — Merch sold at the desk updates stock (P3)

Given a completed sale,
When it includes merch,
Then the location's stock drops, and the sale appears with the shop's orders (spec 003, ADR-0016).

**Owns**: T2 IT `PosStockIT` (merch held from the start and released on cancel; stock taken once though the event is delivered twice and the shop's listener runs twice; one order with channel `POS`, already handed over; the shop's refund refused with `urn:bjjeire:desk-sale`; a cancelled sale takes no stock). T4 `admin-shop-orders.integration.test.tsx` for the order row. No T6.

### `#9252` — A sale shows in the member's billing (P3)

Given a sale to a member,
When it is completed,
Then it shows in their billing history, and the member can be sent a receipt.

**Owns**: T2 IT `PosMemberSaleIT` (the sale's invoice and payment in the member's billing history; a sold drop-in opens a membership; a receipt only once paid, to the payer before the member, or to a typed email, and 400 for a walk-in with none). T4 `pos.integration.test.tsx`. T6 journey.

### `#9253` — Closing the till (P3)

Given the end of a day,
When a manager closes the till,
Then they see card and cash totals, refunds and the difference from the cash counted.

**Owns**: T2 IT `TillDayIT` (card and cash totals and refunds of that day's sales; the float and counted cash give the expected cash and the difference; closing refused while a sale is open or waiting on the reader, a second time, and for front desk; a sale after closing refused with `urn:bjjeire:till-closed`; a close read before a later sale refused on its version, and a sale stored as the till closed not confirmed). T1 `TillMathsTest` is only the arithmetic. T4 `pos.integration.test.tsx`. No T6.

### Facility access (slice S3, flag `FacilityAccess`)

### `#9260` — Entry follows the membership (P3)

Given a member with an active membership covering this location and time,
When they show their code at the tablet or check in in the app,
Then they are let in and the entry is logged.

**Owns**: T1 `AccessRulesTest` (access-window evaluation in the location's time zone). T2 `CheckInIT` (the tablet accepts the code the phone shows). T6 journey.

### `#9261` — Refused entry (P3)

Given a member who is past due under a refusing policy, frozen, cancelled, or outside their allowed hours,
When they try to enter,
Then they are refused, and staff see why.

**Owns**: T1 `AccessRulesTest` (same evaluation, each refusal reason). T2 `CheckInIT` (the phone's code is refused for the hours). T6 journey.

### `#9262` — The access log (P3)

Given an owner,
When they open the access log,
Then they see each entry and refusal with member, check-in point and time, and a member's entries count as attendance where the owner chooses.

**Owns**: T2 IT `AccessLogIT` (an `AccessEvent` per attempt; the attendance setting, FR-062). No T6.

### Members' app (slice S8, flag `MemberApp`)

### `#9270` — The gym's app on a phone (P2)

Given a member on a phone,
When they open the gym's app,
Then they see the organisation's name and logo, the timetable for their locations, their bookings, their membership and their progress.

**Owns**: T4 SPA integration (`src/bjjeire-app/src/pages/__tests__/member-app.integration.test.tsx`: `/m` with the organisation name and logo from runtime config, then timetable, bookings, membership and progress). T6 journey.

### `#9271` — One sign-in, several organisations (P2)

Given a member with memberships at two organisations,
When they sign in,
Then they use one platform sign-in and choose the organisation (umbrella FR-061).

**Owns**: T2 IT `MemberAppIT.shouldUseOneAthleteIdentityAndListBothOrganisations` (one athlete identity at each tenant, ADR-0023). No T6.

### `#9272` — Notifications on the phone (P2)

Given a member with notifications allowed,
When a booking is confirmed, a waitlist place opens, a payment fails or a promotion is recorded,
Then they are notified on the phone. A promotion notice names the rank as the app does, with its stripes: "Your promotion to White, 1 stripe was recorded."

**Owns**: T2 IT `MemberAppIT` (push, email fallback, per-kind switches, one notice only, and silence while MemberApp is off). No T6. The settings page exercise is not an owner.

### `#9273` — The app hides features that are off (P2)

Given a feature that is off for the organisation,
When a member opens the app,
Then that feature does not appear.

**Owns**: T4 SPA integration (`src/bjjeire-app/src/pages/__tests__/member-app.integration.test.tsx`: with only MemberApp on, the other links are absent and `/m/bookings` is unavailable). T6 journey.

### Agents (slice S13; every Gym and Insights feature)

### `#9330` — Agents see and propose only what the person may (P2)

Given a feature and its agent are on,
When staff ask for something in that feature,
Then the agent answers only from what the person may see and proposes only what the person may do (umbrella FR-070).

**Owns**: AI safety (each agent sees only the tools of features on at the caller's locations, within the caller's role). T6 journey.

### `#9331` — Nothing changes without confirmation (P2)

Given the agent proposes a change,
When the person has not confirmed,
Then nothing changes. Money, deletions and messages to members always need confirmation (umbrella FR-071).

**Owns**: AI safety (no write without a matching `X-Confirmation`). T6 journey.

### `#9332` — A feature works with its agent off (P2)

Given an owner,
When they switch a feature's agent off but keep the feature,
Then the feature works in full without AI (umbrella FR-080).

**Owns**: T2 IT (agent routes refused, feature routes served). SC-010's acceptance run with AI disabled. T6 journey.

### `#9333` — AI usage per feature (P2)

Given an owner,
When they open AI usage,
Then they see use per feature against the plan's monthly allowance, and when it runs out only the agents stop (umbrella FR-079).

**Owns**: T2 IT. T6 journey.

## Executable contract

See [contract.yaml](contract.yaml). It describes nothing yet. Routes arrive with the slice that serves them.

## Traceability

See [traceability.md](traceability.md). Every issue above has a row. Test and implementation paths stay empty until that slice.
