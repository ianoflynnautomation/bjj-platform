# Feature Specification: Gym Management and Insights

**Feature Branch**: `010-gym-management-insights`

**Created**: 2026-12-13

**Status**: Accepted, S0 to S12 built (S10, S11 and S12 on 2026-12-19; S8 on 2026-12-20). Implemented for S8 — living spec: [specs/features/gym.md](../features/gym.md). Implemented for S10 to S12 — living spec: [specs/features/insights.md](../features/insights.md). S0 is the records: ADR-0032, ADR-0033, ADR-0034, constitution 1.7.0, and the gym and insights check overlays. S1 ships the feature switches (`#9200`–`#9206`) in [specs/features/platform.md](../features/platform.md). S2 ships members, plans, hand payments and the timetable (`#9210`) in [specs/features/gym.md](../features/gym.md). S3 ships check-in, the offline tablet and access (`#9220`, `#9221`, `#9223`, `#9260`–`#9262`) in that same living spec; `#9222` shipped with booking in S7. S4 ships belt tracking (`#9230`–`#9235`) in that same living spec. S5 ships the dashboard (`#9280`–`#9283`) in the living spec [specs/features/insights.md](../features/insights.md); members drifting waits for S12. S6 ships billing (`#9211`–`#9215`) in [specs/features/gym.md](../features/gym.md); payers save a method on Stripe's hosted page (ADR-0033 amendment). S7 ships booking, waitlists, cancellation rules, private lessons, trials and no-shows (`#9240`–`#9244`, `#9222`) in [specs/features/gym.md](../features/gym.md). S9 ships the till: desk sales by cash or card reader, merch stock, member receipts and closing the day (`#9250`–`#9253`) in [specs/features/gym.md](../features/gym.md). S10 ships reports with export and scheduled emails, and attendance analytics (`#9290`, `#9291`, `#9293`, `#9300`, `#9301`) in [specs/features/insights.md](../features/insights.md); `#9292` and `#9302` wait for the agents in S13. S11 ships the revenue forecast to the financial year end, with its range, a short-history warning and what-ifs (`#9310`–`#9312`), in [specs/features/insights.md](../features/insights.md); the owner sets the financial year end; `#9313` waits for the agents in S13. S12 ships member insights: nightly thriving, steady and drifting labels with their reasons, under-18s left out, a template drafted message staff send themselves, the 90-day look-back, the member's opt-out at `/m/settings` and the notice on `/join` (`#9320`–`#9324`), plus members drifting on the dashboard, in [specs/features/insights.md](../features/insights.md); AI-drafted messages wait for S13. S8 ships the members' app (`#9270`–`#9273`) in [specs/features/gym.md](../features/gym.md): the phone home at `/m`, Web Push with email fallback, and one athlete sign-in that can open another organisation. Slice S13 is not built. Design record for the gym-management half of the platform. It expands sub-record **010 Memberships** in the umbrella [specs/005-bjj-gym-platform/](../005-bjj-gym-platform/spec.md) (Story 5, FR-040 to FR-047, FR-074) into two modules made of separately switchable features, and it adds features the umbrella did not plan: booking, point of sale, facility access, a members' mobile app, more payment methods, reporting, attendance analytics, revenue forecasting and member insights. Directory numbers no longer match the umbrella plan's sub-record numbers (`specs/008` and `specs/009` went to other work), so this record cites the umbrella by name. `tasks.md` splits it into slices S0–S13, each shipping on its own. Requirement ids `#9200`–`#9339` are provisional.

**Input**: User description: "i want to esure these features are planned for admin re these features are added as part of admin Belt Tracking, Memberships, Booking, Billing, Point-of-sale, Facility Access, Mobile App, Payment Processors, Attendance also for metrics and dashboard these features should be planned Reporting, Attendance Analytics, Dashboard, Revenue Forecasting, Member Insights. for metrics i would like to add and plan for Reporting — Revenue, retention, attendance, the answers you actually ask for. Attendance analytics — Peak hours, class trends, and which sessions fill. Dashboard — One screen for where your gym stands today. Revenue forecasting — See where your income lands by year-end, from real billing. Member insights — Spot who's thriving and who's drifting before they cancel. some of these features might already be added. these feature should also be created with agentic ai in mind. the features should be built agentically if it makes sense and cost effective that prices would still be afortable for sales for gyms. these features should also be plugins or feature flags. not all gyms want to use all these features. some gyms on want simple solution. other gyms want the full features. see https://gymdesk.com/platform-overview for reference. But i want my app to be more modern and agentic"

## What already exists or is already planned

| Feature the user named | Where it stands | What this record adds |
|---|---|---|
| Memberships | Planned in umbrella Story 5 (`#9040`, `#9041`, `#9043`). Not built | Plans that need no online billing, family members, and the feature switch |
| Billing | Planned in umbrella `#9042`, `#9043`. Stripe Connect accounts built in spec 007 | Invoices, discounts, family payers, payment-method choice, the billing agent |
| Attendance | Planned in umbrella `#9044`. Not built | Check-in methods, no-shows, roll call |
| Belt Tracking | One line in umbrella `#9045`. Competition divisions carry belts today, members do not | Belt systems, requirements, promotion readiness, history |
| Dashboard | One line in umbrella `#9046`. The shop dashboard (spec 003) exists for merch only | A "today" screen across members, classes, money and risk |
| Member Insights | Umbrella `#9074` (members at risk, drafts only) | Thriving signals as well as drifting ones, and a health view per member |
| Booking, Point of sale, Facility access, Mobile app, Payment processors, Reporting, Attendance analytics, Revenue forecasting | Not planned. The umbrella's Out of Scope rules out native mobile apps and point-of-sale hardware | All of it. The mobile app is an installable web app, payments stay on Stripe, and facility access is check-in only (Clarifications, 2026-12-13) |
| Feature switches | Umbrella FR-016: the plan turns whole modules on or off | One switch per feature inside a module, plus Essentials and Complete presets |

## Terms

- **Module**: a group of features a plan can include. This record adds two: **Gym** (running the gym day to day) and **Insights** (figures about the gym). The umbrella's **Memberships** module becomes the **Gym** module.
- **Feature**: one switchable part of a module, such as Booking or Revenue forecasting. A Gym feature is on for every location of an organisation or for chosen locations. An Insights feature is on or off for the whole organisation.
- **Entitlement**: whether the organisation's plan includes a feature. An owner can switch on only the features their plan includes.
- **Preset**: a named set of features an owner can apply in one step. **Essentials** is the simple set; **Complete** is every feature the plan includes.
- **Belt system**: the ranks an organisation awards, defined once for all its locations, such as the adult belts (white, blue, purple, brown, black) or the children's belts (white, grey, yellow, orange, green), each with up to four stripes.
- **Promotion readiness**: a member has met the requirements a belt system sets for the next stripe or belt. It is a suggestion to a coach, never a promotion.
- **Booking**: a member's reserved place in a class, a private lesson or a trial.
- **Point of sale**: selling at the front desk: drop-ins, class packs, merch and drinks, paid in person.
- **Facility access**: deciding whether a member may enter, from their membership, at a check-in point (front-desk tablet, code or the members' app). Door hardware is not connected for now.
- **Member health**: a per-member view of attendance, payment, bookings and progress, labelled *thriving*, *steady* or *drifting*.
- **Agent**: an AI helper that works inside one feature. It acts as the person using it, shows what it would change, and changes nothing until that person confirms (umbrella FR-070, FR-071).

## Clarifications

### Session 2026-12-13

- Owner request: every feature in this record is a plugin or feature flag. Some gyms want a simple setup, others want every feature.
- Owner request: the features are built with agentic AI in mind, wherever it pays for itself and keeps plans affordable for gyms.
- Owner request: Gymdesk is the reference, but the product should feel more modern and more agentic.
- Q1: What kind of members' mobile app? → A: An installable web app with the organisation's name and logo. No native store apps for now. This replaces the umbrella's "the web app works on phones" with an app members can install, and keeps native apps out of scope.
- Q2: Which payment processors and methods? → A: Stripe only for now: card, Apple Pay and Google Pay, bank debit (SEPA, BACS, ACH) and Stripe in-person card readers. Design it so other processors (such as Square or Adyen) can be added later without changing how the features behave.
- Q3: Does facility access connect to door hardware? → A: Not for now. Facility access is check-in only (tablet, code or app), with access rules and an access log. Door hardware is a later record.
- Q: Which features in this record must be finished before outside gyms can sign up? → A: All of them. Every Gym and Insights feature, and its agent, is part of the launch gate.
- Q: Is each feature switched for the whole organisation or per location? → A: The plan decides what the organisation may use. The owner switches each Gym feature on for every location or for chosen ones. Insights features are switched for the whole organisation.
- Q: Are belt systems defined per organisation or per location, and does rank carry across locations? → A: The organisation defines belt systems and requirements once. Each location chooses which systems it uses. A member holds one rank across the organisation.
- Q: Are adult members told they're labelled, and can they opt out? → A: Members are told in the organisation's privacy notice when they join. Labels are shown only to staff. A member can opt out in their settings, and is then left out of labels and drafted messages.
- Q: Does the forecast's "year-end" mean 31 December or the organisation's financial year end? → A: The organisation's financial year end, set by the owner, defaulting to 31 December.
- S1: There is no named sellable plan catalogue yet. Essentials and Complete are presets, not plans. Switching on a feature the entitlement does not include answers 409 `urn:bjjeire:feature-not-entitled` with "{Feature} is not included in this organisation's plan." The features page says "Not included in your plan." Naming a sellable plan waits until a plan catalogue exists (`#9202`).

## User Scenarios & Testing _(mandatory)_

User stories are prioritised journeys. Each story is independently testable. Requirement ids are provisional, `#9200` onward in the platform epic.

### User Story 1 - An owner chooses which features their gym uses (Priority: P1)

An owner opens the features page and sees each feature in the Gym and Insights modules: what it does, whether their plan includes it, and whether it is on. A small gym applies **Essentials** and gets members, a timetable, attendance, belt tracking and the dashboard, and nothing else in its menus. A large chain applies **Complete**. Either can switch single features on or off later.

**Why this priority**: The owner's main request. Every other story depends on its feature being switched on, and a simple gym must not have to wade through a full product.

**Independent Test**: In an organisation whose plan includes every feature, apply Essentials. Booking, point of sale and the Insights features disappear from staff menus and member pages, and their requests are refused. Switch Booking on, and it appears without a release.

**Acceptance Scenarios**:

1. **`#9200`**: **Given** an owner, **When** they open the features page, **Then** they see every Gym and Insights feature with a one-line description, whether their plan includes it, whether it is on, and which features it needs
2. **`#9201`**: **Given** an owner applies the Essentials preset, **When** staff and members next load the site, **Then** only members, membership plans, timetable, attendance, belt tracking and the dashboard appear, and requests to any other Gym or Insights feature are refused
3. **`#9202`**: **Given** a feature the plan does not include, **When** the owner tries to switch it on, **Then** they are told it is not included in this organisation's plan, and nothing changes. A named sellable plan is not part of this slice
4. **`#9203`**: **Given** a feature that needs another (Revenue forecasting needs Billing), **When** the owner switches it on, **Then** they are offered to switch on what it needs as well, or told why it cannot be switched on
5. **`#9204`**: **Given** a feature holding live data (active autopay, future bookings, access rules), **When** the owner switches it off, **Then** they see what will stop and what is kept, and must confirm. Its data is kept and comes back when the feature is switched on again
6. **`#9206`**: **Given** a chain with Booking on only at its Dublin location, **When** a member views the timetable, **Then** they can book Dublin classes, and classes at other locations show without booking. Requests to book elsewhere are refused
7. **`#9205`**: **Given** a manager, coach or front-desk login, **When** they open the features page, **Then** it is refused. Only owners switch features

---

### User Story 2 - Members join and are billed (Priority: P1)

An owner creates membership plans. A gym that takes money outside the platform (cash, bank transfer) records members and marks payments by hand, with Billing off. A gym with Billing on takes recurring card or bank payments, sends invoices and receipts, and lets one parent pay for a family.

**Why this priority**: Members are the core record every other feature reads. It extends umbrella Story 5.

**Independent Test**: With Billing off, add a member on a monthly plan and mark the month paid. Switch Billing on, sell a family plan where a parent pays for two children, and see one charge, one receipt and three members.

**Acceptance Scenarios**:

1. **`#9210`**: **Given** Billing is off, **When** staff add a member on a plan, **Then** the member is active, payments are recorded by hand (paid, unpaid, method), and no card is asked for
2. **`#9211`**: **Given** Billing is on, **When** a member joins online, **Then** they choose a plan, sign the waiver, choose a payment method the organisation accepts, and are charged each period until they cancel (umbrella `#9041`)
3. **`#9212`**: **Given** a parent pays for a family, **When** they join with two children, **Then** each child is a member with their own attendance and belts, the parent receives one charge and one receipt per period, and the parent manages the children's bookings
4. **`#9213`**: **Given** an owner creates a discount (a percentage or an amount, for some periods or for good), **When** a member joins with it or staff apply it, **Then** the charge reflects it and the receipt shows it
5. **`#9214`**: **Given** a renewal fails, **When** the organisation's retry schedule runs out, **Then** the member is past due, the member and the owner are told, and access follows the owner's past-due policy (umbrella `#9042`)
6. **`#9215`**: **Given** Billing is on, **When** an owner opens a member's billing, **Then** they see every invoice, payment, refund, discount and failed attempt, and can refund under their role (umbrella FR-022, spec 007 roles)

---

### User Story 3 - Members check in and attendance is recorded (Priority: P1)

Members check in at a front-desk tablet, by scanning a code, in the members' app, or a coach takes the roll. Attendance counts towards belts, analytics and member health.

**Why this priority**: Attendance feeds belt tracking, every Insights feature and member health. Without it there is nothing to measure.

**Independent Test**: Check one member in at a self-service tablet, one by code, and one by the coach's roll call for the same class. All three show on the class list and in each member's history.

**Acceptance Scenarios**:

1. **`#9220`**: **Given** a class on the timetable, **When** a member checks in by tablet, code or app, or a coach marks them on the roll, **Then** one attendance is recorded for that member and class, however many times they check in
2. **`#9221`**: **Given** a member whose membership does not cover this location or class, or is past due under a refusing policy, **When** they check in, **Then** they are refused with the reason, and staff can override with a recorded reason (umbrella FR-047)
3. **`#9222`**: **Given** a member booked a class (Booking on), **When** the class ends without their check-in, **Then** they are recorded as a no-show
4. **`#9223`**: **Given** the front-desk tablet loses its connection, **When** members keep checking in, **Then** check-ins are kept on the tablet and recorded without duplicates when it reconnects, and the tablet shows it is offline

---

### User Story 4 - Coaches track belts and promotions (Priority: P2)

The organisation defines its belt systems once, and each location uses one or more of them. An owner can set requirements for each stripe and belt: classes attended, time at the current rank, and techniques from a curriculum. Coaches see who is ready, review them and record promotions. Members see their rank, history and what's left for the next stripe.

**Why this priority**: The first feature the user listed, and a reason BJJ gyms choose a BJJ-specific product over a generic one.

**Independent Test**: Give the blue-belt first stripe a 30-class requirement. A member reaching 30 classes appears on the coach's readiness list. The coach promotes them, and the member sees the stripe and its date.

**Acceptance Scenarios**:

1. **`#9230`**: **Given** an owner, **When** they set up the organisation's belt systems, **Then** they can use the adult and children's systems as provided, or edit names, colours, stripe counts and order, and choose which systems each location uses
2. **`#9231`**: **Given** requirements for the next stripe or belt, **When** a member meets them, **Then** they appear on the coach's readiness list with what they met. Nothing is awarded until a coach records it (umbrella FR-081)
3. **`#9232`**: **Given** a coach, **When** they record a promotion, **Then** it shows on the member's profile with the date and the coach, and the member is told
4. **`#9233`**: **Given** a member, **When** they open their progress, **Then** they see their rank, their promotion history, and what is left for the next stripe where requirements are set
5. **`#9235`**: **Given** a member promoted at one location, **When** they train at another location of the same organisation, **Then** they hold the same rank there, and their time at rank and classes at every location count towards the next stripe
6. **`#9234`**: **Given** a member imported from another system with a belt and a promotion date, **When** the import is confirmed, **Then** their rank and history are kept and time at rank counts from that date

---

### User Story 5 - Members book classes, private lessons and trials (Priority: P2)

Members book a place in classes that have a capacity, join a waitlist when one is full, and cancel within the owner's window. Coaches offer private-lesson times. Visitors book a trial class from the gym's public page.

**Why this priority**: Capacity matters for popular classes, and trial booking brings in new members. Many small gyms don't need it, so it is off in Essentials.

**Independent Test**: Set a class to 2 places. Two members book, a third joins the waitlist. One cancels, the third is moved in and told.

**Acceptance Scenarios**:

1. **`#9240`**: **Given** a class with a capacity, **When** a member books it, **Then** they hold a place, and when it is full they can join the waitlist
2. **`#9241`**: **Given** a waitlist, **When** a booked member cancels, **Then** the first person waiting is moved in and told, before the owner's cut-off before class
3. **`#9242`**: **Given** an owner's cancellation window, **When** a member cancels late or doesn't show, **Then** the owner's rule applies (counted as attended for a class pack, a fee, or nothing), and the member was told the rule when booking
4. **`#9243`**: **Given** a coach's private-lesson times, **When** a member books one and pays (Billing on) or is marked to pay (Billing off), **Then** the time is held, and the coach and member are told
5. **`#9244`**: **Given** a visitor on the gym's public page, **When** they book a trial class with their name and email, **Then** they get a confirmation, staff see the trial on the class list, and the visitor is offered membership after the class

---

### User Story 6 - The front desk sells in person (Priority: P3)

Front-desk staff sell drop-ins, class packs, memberships, merch and drinks at the desk, paid by card in person or recorded as cash, and give a receipt.

**Why this priority**: Useful for busy gyms with a shop shelf. Many gyms sell nothing in person.

**Independent Test**: Front desk sells a drop-in and a rash guard together, taken by card in person. Stock drops by one, the drop-in member can check in, and a receipt is emailed.

**Acceptance Scenarios**:

1. **`#9250`**: **Given** front desk with Point of sale on, **When** they add items (drop-in, class pack, membership, merch product, other item) to a sale, **Then** they see the total with tax and take payment by card in person or record it as cash
2. **`#9251`**: **Given** a completed sale, **When** it includes merch, **Then** the location's stock drops, and the sale appears with the shop's orders (spec 003, ADR-0016)
3. **`#9252`**: **Given** a sale to a member, **When** it is completed, **Then** it shows in their billing history, and the member can be sent a receipt
4. **`#9253`**: **Given** the end of a day, **When** a manager closes the till, **Then** they see card and cash totals, refunds and the difference from the cash counted

---

### User Story 7 - Access follows the membership (Priority: P3)

A member's membership decides whether they may enter: which locations, which hours (for example, open mat only), and what happens when they are past due or frozen. Members show their code at the front-desk tablet or check in in the app, and every entry and refusal is logged. Door hardware is not connected for now (Q3).

**Why this priority**: Gyms with open-mat hours and off-peak plans need access rules beyond class check-in. Without door hardware it builds on Story 3's check-in points.

**Independent Test**: Give a plan open-mat hours only. Its member is let in during open mat and refused at another time, a past-due member is refused at the tablet, and both refusals show in the access log.

**Acceptance Scenarios**:

1. **`#9260`**: **Given** a member with an active membership covering this location and time, **When** they show their code at the tablet or check in in the app, **Then** they are let in and the entry is logged
2. **`#9261`**: **Given** a member who is past due under a refusing policy, frozen, cancelled, or outside their allowed hours, **When** they try to enter, **Then** they are refused, and staff see why
3. **`#9262`**: **Given** an owner, **When** they open the access log, **Then** they see each entry and refusal with member, check-in point and time, and a member's entries count as attendance where the owner chooses

---

### User Story 8 - Members use the platform on their phone (Priority: P2)

Members use an app on their phone to see the timetable, book, check in, see their belt progress, pay and manage their membership. It carries the gym's name and logo (ADR-0026).

**Why this priority**: Members expect an app, and it carries booking, check-in and progress. It is an installable web app, so it ships with every release and needs no store review (Q1).

**Independent Test**: On a phone, a member installs the app, signs in with the platform athlete sign-in, books a class, checks in by code and sees their stripe count.

**Acceptance Scenarios**:

1. **`#9270`**: **Given** a member on a phone, **When** they open the gym's app, **Then** they see the organisation's name and logo, the timetable for their locations, their bookings, their membership and their progress
2. **`#9271`**: **Given** a member with memberships at two organisations, **When** they sign in, **Then** they use one platform sign-in and choose the organisation (umbrella FR-061)
3. **`#9272`**: **Given** a member with notifications allowed, **When** a booking is confirmed, a waitlist place opens, a payment fails or a promotion is recorded, **Then** they are notified on the phone
4. **`#9273`**: **Given** a feature that is off for the organisation, **When** a member opens the app, **Then** that feature does not appear

---

### User Story 9 - An owner sees where the gym stands today (Priority: P1)

An owner, or a manager for their locations, opens one screen: today's classes and how full they are, check-ins so far, new members and trials this week, failed payments, members drifting, and revenue this month against last month. Each figure leads to the list behind it.

**Why this priority**: The first screen an owner sees each day. It's part of Essentials so even the simplest setup shows value.

**Independent Test**: With seeded data, the dashboard's figures match the lists behind them, and a manager scoped to one location sees only that location's figures.

**Acceptance Scenarios**:

1. **`#9280`**: **Given** an owner, **When** they open the dashboard, **Then** they see today's classes with bookings or check-ins, active members, new members and trials this week, and members drifting. Revenue and failed payments appear when Billing is on
2. **`#9281`**: **Given** a figure on the dashboard, **When** the owner selects it, **Then** they see the members, classes or payments behind it, and the counts match
3. **`#9282`**: **Given** a manager scoped to some locations, or a coach, **When** they open the dashboard, **Then** they see only their locations, and coaches and front desk see no money figures (spec 007 roles)
4. **`#9283`**: **Given** a feature is off, **When** the dashboard loads, **Then** its figures are left out without error

---

### User Story 10 - An owner gets reports and asks their own questions (Priority: P2)

An owner opens reports on revenue, retention and attendance for any period and location, exports them, and has them emailed on a schedule. They can also ask in plain language ("How many members joined in March and are still here?") and get the figure, a table or chart, and how it was worked out.

**Why this priority**: "The answers you actually ask for." Fixed reports cover the common questions; asking covers the rest.

**Independent Test**: Open the retention report for last quarter, export it, and ask the same question in plain language. The figures match.

**Acceptance Scenarios**:

1. **`#9290`**: **Given** Reporting is on, **When** an owner opens reports, **Then** they can view revenue (by plan, location, item and payment method), retention (joins, cancellations, churn rate, how long members stay, retention by join month) and attendance, for a chosen period and locations
2. **`#9291`**: **Given** any report, **When** the owner exports it or schedules it, **Then** they get a spreadsheet file, or an email with it on the chosen day, holding only what that person may see
3. **`#9292`**: **Given** the Reporting agent is on, **When** an owner asks a question in plain language, **Then** they get the answer with a table or chart, the period and locations it covers, and how it was worked out. Every figure comes from the platform's records, never estimated by the AI
4. **`#9293`**: **Given** a question the person may not see the answer to (a coach asks about revenue), **When** they ask, **Then** they're told it's outside their role, and given nothing

---

### User Story 11 - An owner sees attendance patterns (Priority: P2)

An owner sees peak hours, attendance trends by class and coach, which sessions fill and which run empty, and gets suggestions for the timetable.

**Why this priority**: Helps gyms put classes where members come, and stop running empty ones.

**Independent Test**: With 12 weeks of seeded attendance, the peak-hours heatmap shows the seeded peak, and a class seeded under 25% full is listed as running empty.

**Acceptance Scenarios**:

1. **`#9300`**: **Given** Attendance analytics is on and attendance history, **When** an owner opens it, **Then** they see attendance by hour and weekday for each location, and how it changes over time
2. **`#9301`**: **Given** classes with a capacity or a usual size, **When** the owner views class trends, **Then** they see each class's average fill, its trend, and which classes fill and which run under a chosen level
3. **`#9302`**: **Given** the Attendance agent is on, **When** the owner asks for timetable suggestions, **Then** they get proposed changes with the figures behind each one, and nothing changes on the timetable until they confirm

---

### User Story 12 - An owner sees where income lands by year-end (Priority: P3)

From real billing (active plans, scheduled renewals, freezes, class-pack use and the gym's own cancellation rate), the owner sees revenue expected for each month to the organisation's financial year end, with a range, and can try "what if" changes such as a price rise or a new location.

**Why this priority**: Valuable for chains planning money. It needs Billing and some months of history, so it comes after the core.

**Independent Test**: With 12 months of seeded billing, a forecast made at month 9 for months 10 to 12 falls within the shown range of the seeded actuals.

**Acceptance Scenarios**:

1. **`#9310`**: **Given** Revenue forecasting and Billing are on, **When** an owner opens the forecast, **Then** they see expected revenue per month to the organisation's financial year end (31 December unless the owner set another), a low and high range, and what it is based on
2. **`#9311`**: **Given** less than three months of billing history, **When** the owner opens the forecast, **Then** they're told the forecast is uncertain and why, and see a forecast from scheduled renewals only
3. **`#9312`**: **Given** the forecast, **When** the owner tries a change (price change, more joiners, lower cancellations, a new location), **Then** they see the effect beside the base forecast, and nothing changes in billing
4. **`#9313`**: **Given** the forecasting agent is on, **When** the owner asks why the forecast moved, **Then** they get an explanation built from the same figures

---

### User Story 13 - Coaches see who's thriving and who's drifting (Priority: P2)

Each member has a health view: attendance against their own usual, bookings, payments, freezes and progress, labelled thriving, steady or drifting with the reasons. Coaches see who's drifting before they cancel, with a drafted message to send if they choose. They also see who's thriving: close to a promotion, on a long streak, or likely to refer friends.

**Why this priority**: Keeps members, which is the gym's income. Extends umbrella `#9074`.

**Independent Test**: A member seeded with attendance falling from three a week to none over four weeks is listed as drifting, with the reason. A member seeded at four a week for twelve weeks and near a stripe is listed as thriving.

**Acceptance Scenarios**:

1. **`#9320`**: **Given** Member insights is on, **When** a coach or owner opens it, **Then** they see members labelled thriving, steady or drifting, each with the reasons (attendance against their own usual, missed bookings, failed payments, freezes, time since last promotion)
2. **`#9321`**: **Given** a drifting member, **When** the coach opens them, **Then** they see a drafted personal message that is sent only if a person sends it (umbrella FR-074)
3. **`#9322`**: **Given** a member under 18, **When** health is worked out, **Then** they are left out of labels and drafted messages (umbrella FR-078)
4. **`#9324`**: **Given** an adult member, **When** they join, **Then** the organisation's privacy notice tells them that staff see a health label worked out from their attendance, bookings and payments. **When** they opt out in their settings, **Then** they are left out of labels and drafted messages from the next calculation, and staff see only that they opted out
5. **`#9323`**: **Given** members who were labelled drifting, **When** an owner looks back after 90 days, **Then** they see how many cancelled, so they can judge how well the labels work

---

### User Story 14 - Agents work inside each feature (Priority: P2)

Staff can ask an agent in each feature to do routine work: "Check in Ana and sell her a drop-in", "Who's ready for their blue belt?", "Move Thursday's 7pm class to 7:30 and tell the booked members", "Why did revenue drop in May?". The agent works out the change, shows it, and acts only after the person confirms. Gyms can also connect their own AI tools to the same actions (umbrella R17).

**Why this priority**: Makes the product more agentic than its competitors, while keeping each agent optional and its cost inside the plan.

**Independent Test**: As front desk, ask the agent to check a member in and sell a drop-in. It shows both changes, does nothing until confirmed, and the AI activity log records them.

**Acceptance Scenarios**:

1. **`#9330`**: **Given** a feature and its agent are on, **When** staff ask for something in that feature, **Then** the agent answers only from what the person may see and proposes only what the person may do (umbrella FR-070)
2. **`#9331`**: **Given** the agent proposes a change, **When** the person has not confirmed, **Then** nothing changes. Money, deletions and messages to members always need confirmation (umbrella FR-071)
3. **`#9332`**: **Given** an owner, **When** they switch a feature's agent off but keep the feature, **Then** the feature works in full without AI (umbrella FR-080)
4. **`#9333`**: **Given** an owner, **When** they open AI usage, **Then** they see use per feature against the plan's monthly allowance, and when it runs out only the agents stop (umbrella FR-079)

---

### Edge Cases

- An owner switches Billing off while members are on autopay. They must choose: keep collecting until each member's current period ends, or stop now and mark future payments as manual. Members are told either way. Billing history is kept.
- An owner downgrades to a plan without a feature that holds data. The feature goes read-only for 30 days so the owner can export, then is hidden. Its data is kept until the organisation closes.
- A member is in two families, such as children with separated parents. Each payer sees only the members they pay for, and bookings can be made by either.
- A class is cancelled with members booked. Every booked member is told, class-pack credits come back, and no one is marked a no-show.
- A coach changes a belt system after members hold ranks in it. Existing ranks and history stay as recorded, and the change applies to future promotions.
- A member checks in twice at two locations within minutes. Both are kept, and the second is flagged for staff.
- A member's phone does not support notifications from an installed web app (some older phones). They still get the same messages by email, and the app says so when they turn notifications on.
- A card payment at the desk is declined. The sale stays open, and staff can try again, take cash, or cancel.
- The forecast is opened in the last month of the financial year. It shows the rest of this month and the whole of the next financial year, marked as such.
- A forecast with a location opened this month. The new location is shown separately, marked as having no history.
- A plain-language question is ambiguous ("last month" at a chain spread across time zones). The agent says how it read the question and offers the other reading.
- A member deletes their account. Their attendance stays in the gym's figures without their name, and they leave every list and drafted message.
- A membership covers two locations, and Billing is on at only one. The member is billed through the platform if they joined at the Billing location, and paid by hand otherwise (umbrella FR-021: payment belongs to the location where they joined).
- A family's children train at different locations with different features on. Each child sees the features of the location they're using.
- A location stops using a belt system its members hold ranks in. Their ranks and history are kept, and are shown again if the location uses the system later or the member trains where it's used.
- Two staff record the same promotion at the same moment. One is kept; the other is told it was already recorded.

## Requirements _(mandatory)_

### Feature switches and presets

- **FR-001**: Each feature in this record MUST have its own switch per organisation: Gym module — Members and plans, Timetable, Attendance, Belt tracking, Billing, Booking, Point of sale, Facility access, Mobile app; Insights module — Dashboard, Reporting, Attendance analytics, Revenue forecasting, Member insights.
- **FR-002**: Members and plans, and Timetable, MUST be on whenever the Gym module is on. Every other feature MUST be switchable on its own, within the plan's entitlement. The plan's entitlement applies to the whole organisation.
- **FR-002a**: An owner MUST be able to switch each Gym feature on for every location or for chosen locations. A feature on at some locations MUST apply only there: members, staff and the app see it and can use it only at those locations. Insights features MUST be switched for the whole organisation, and their figures cover only the locations where the features they read are on.
- **FR-002b**: A newly added location MUST get the features that are on for every location, and none of those switched on only for chosen locations, until the owner chooses.
- **FR-003**: A switched-off feature MUST be hidden from staff, members and the members' app, and its requests MUST be refused, failing closed as today's flags do (constitution principle V, umbrella FR-016).
- **FR-004**: The platform MUST know which features need which: Booking needs Timetable; Point of sale needs Billing for card payments; Revenue forecasting needs Billing; Attendance analytics and Member insights need Attendance; Facility access needs Attendance. It MUST NOT allow a feature on without what it needs.
- **FR-005**: The platform MUST offer two presets: **Essentials** (Members and plans, Timetable, Attendance, Belt tracking, Dashboard) and **Complete** (everything the plan includes). Applying a preset MUST show the changes before they take effect.
- **FR-006**: Only owners MUST be able to switch features and agents. Each switch MUST be recorded with who and when.
- **FR-007**: Switching a feature off MUST NOT delete its data. Switching a feature with live obligations off (autopay, future bookings, access rules) MUST show what stops and need confirmation.
- **FR-008**: A switch change MUST take effect for staff and members within one minute, with no release and no restart visible to users.
- **FR-009**: Each feature that has an agent MUST have a separate agent switch, off by default for new organisations on a plan without an AI allowance.

### Members, plans and billing

- **FR-010**: Owners MUST be able to create plans (recurring, fixed term, class pack, drop-in, free) for one location, several or all, as umbrella FR-040 sets out.
- **FR-011**: With Billing off, staff MUST be able to record payments by hand (amount, date, method) and see who is unpaid.
- **FR-012**: With Billing on, the platform MUST take recurring payments, send invoices and receipts, retry failed payments on the owner's schedule, and handle past due as umbrella FR-042 sets out.
- **FR-013**: One payer MUST be able to pay for several members (a family), with one charge and one receipt per period. Each member keeps their own attendance, belts and bookings.
- **FR-014**: Owners MUST be able to create discounts (percentage or amount, for a number of periods or for good, for chosen plans) and apply them at joining or later.
- **FR-015**: Prices and receipts MUST show tax where the location's country needs it, in the location's currency.
- **FR-016**: Members MUST be able to pay with the payment methods the organisation turns on, from those the platform supports. At launch the processor is Stripe, and the methods are card, Apple Pay, Google Pay, bank debit (SEPA, BACS, ACH) and Stripe in-person card readers (Q2).
- **FR-018**: Adding another payment processor later MUST NOT change how members, staff, reports or forecasts behave. Every feature MUST read money from the platform's own records of invoices, payments and refunds, never from one processor's records.
- **FR-017**: Money MUST still go to the organisation's own payment account, with the platform fee, and never be held by the platform (umbrella FR-021, ADR-0025).

### Attendance and check-in

- **FR-020**: Members MUST be able to check in by self-service tablet, by code, in the members' app, or by a coach's roll call. Each MUST record at most one attendance per member per class.
- **FR-021**: Check-in MUST refuse a member whose membership doesn't cover the location, class or time, or who is past due or frozen under a refusing policy, with the reason. Staff MAY override with a recorded reason.
- **FR-022**: A booked member who doesn't check in MUST be recorded as a no-show when the class ends.
- **FR-023**: A self-service tablet MUST keep accepting check-ins while offline and record them without duplicates when it reconnects (the same rule as umbrella FR-038).

### Belt tracking

- **FR-030**: The organisation MUST be able to use the adult and children's belt systems as provided, or define its own, with names, colours, stripe counts and order. Belt systems and their requirements MUST be defined once for the organisation, and each location MUST choose which systems it uses.
- **FR-035**: A member MUST hold one rank per belt system across the organisation. Attendance at any of the organisation's locations MUST count towards that member's requirements.
- **FR-031**: Owners MAY set requirements for each stripe and belt: classes attended, time at the current rank, minimum age, and curriculum techniques signed off by a coach.
- **FR-032**: The platform MUST list members who meet the requirements for their next stripe or belt. Only an owner, a manager or a coach MUST be able to record a promotion (the `BELT_PROMOTE` row of the plan); neither the platform nor an agent awards one (umbrella FR-081).
- **FR-033**: Each promotion MUST record the member, rank, date and the coach. Members MUST see their rank, history and remaining requirements.
- **FR-034**: Imported ranks and promotion dates MUST be kept (umbrella FR-073).

### Booking

- **FR-040**: Owners MUST be able to give a class a capacity and a booking window, and choose whether booking is required, optional or off for that class.
- **FR-041**: A full class MUST offer a waitlist. When a place frees up before the owner's cut-off, the first person waiting MUST be moved in and told.
- **FR-042**: Owners MUST be able to set a cancellation window and a rule for late cancellations and no-shows, shown to members when they book.
- **FR-043**: Coaches MUST be able to offer private-lesson times that members book, with payment through Billing or recorded by hand.
- **FR-044**: Visitors MUST be able to book a trial class from the public page with a name and email, within limits the owner sets (number of trials per person, which classes).
- **FR-045**: A cancelled class MUST tell every booked member, return class-pack credits, and record no no-shows.

### Point of sale

- **FR-050**: Front desk MUST be able to sell drop-ins, class packs, memberships, merch products and other items the owner lists, in one sale.
- **FR-051**: A sale MUST take payment by card in person or be recorded as cash, and MUST be able to send a receipt.
- **FR-052**: Merch sold at the desk MUST reduce the location's stock and appear with the shop's orders (ADR-0016).
- **FR-053**: Managers MUST be able to close the till for a day and see card and cash totals, refunds and the cash difference.
- **FR-054**: In-person card readers MUST be ones the platform's payment provider supplies. Receipt printers, barcode scanners and cash drawers are out of scope.

### Facility access

- **FR-060**: Access MUST follow the member's membership: location, allowed hours, and past-due or frozen status under the owner's policy.
- **FR-061**: Every entry and refusal MUST be logged with member, check-in point (tablet, code or app) and time, and owners MUST be able to view the log.
- **FR-062**: Owners MUST be able to choose whether entries count as attendance.
- **FR-063**: Facility access MUST work through check-in points only (front-desk tablet, code, the members' app). Plans MAY limit access by hours. Connecting door hardware is out of scope for now (Q3).

### Members' mobile app

- **FR-070**: Members MUST be able to see the timetable, book, check in, see their progress, pay and manage their membership from a phone, with the organisation's name and logo.
- **FR-071**: The app MUST use the platform athlete sign-in and let a member with several organisations choose between them (umbrella FR-061).
- **FR-072**: Members MUST be able to get notifications on the phone for bookings, waitlist places, payment problems and promotions, and turn each kind off.
- **FR-073**: The app MUST show only the features the organisation has on.
- **FR-074**: The members' app MUST be an installable web app, released with the rest of the platform. Notifications go to the phone where it supports them, and by email otherwise (Q1).

### Insights

- **FR-080**: The dashboard MUST show, for the person's locations: today's classes with bookings or check-ins, active members, new members and trials this week, members drifting, and, with Billing on and for roles allowed money figures, revenue this month against last month and failed payments.
- **FR-081**: Every dashboard and report figure MUST lead to the records behind it, and the counts MUST match.
- **FR-082**: Reporting MUST cover revenue (by plan, location, item and payment method), retention (joins, cancellations, churn rate, average length of membership, retention by join month) and attendance, for a chosen period and locations, with export to a spreadsheet file and scheduled emails.
- **FR-083**: Attendance analytics MUST show attendance by hour and weekday per location, trends by class and coach, and each class's average fill against capacity or usual size.
- **FR-084**: Revenue forecasting MUST project revenue per month to the organisation's financial year end, which an owner sets and which defaults to 31 December, from active plans, scheduled renewals, freezes, class-pack use and the organisation's own cancellation and join rates, with a low and high range and what it is based on. It MUST say when history is too short to be reliable.
- **FR-085**: Revenue forecasting MUST let an owner try changes (price, joiners, cancellations, a new location) without changing billing.
- **FR-086**: Member insights MUST label each adult member thriving, steady or drifting, with the reasons, from attendance against their own usual, bookings, payments, freezes and progress. Members under 18 MUST be left out of labels and drafted messages.
- **FR-086a**: Labels MUST be shown only to staff allowed to see Member insights, never to the member. The join flow MUST show the organisation's privacy notice, which says members are labelled and how to opt out. An adult member MUST be able to opt out in their settings, and is then left out of labels and drafted messages until they opt back in.
- **FR-087**: Member insights MUST show, after 90 days, how many members labelled drifting went on to cancel.
- **FR-088**: Every figure, label and forecast MUST be worked out by fixed, repeatable rules from the organisation's own records. AI MAY explain figures and draft text, but MUST NOT produce a figure itself.
- **FR-089**: Insights MUST respect roles and locations: managers see their locations; coaches and front desk see no money figures (spec 007 roles).

### Agents

- **FR-090**: Each of these features MUST offer an agent where switched on: Members and billing (joining, freezes, failed-payment follow-up), Attendance (check-ins at the desk), Belt tracking (readiness review), Booking (moving and cancelling classes, waitlists), Point of sale (building a sale), Reporting (plain-language questions), Attendance analytics (timetable suggestions), Revenue forecasting (explaining the forecast), Member insights (drafting messages).
- **FR-091**: Agents MUST follow umbrella FR-070 to FR-082: they act as the person, propose before changing, need confirmation for money, deletions and messages, are logged, keep data in the organisation's region, and do not decide promotions, refunds or cancellations.
- **FR-092**: Every staff action in this record MUST also be available to the organisation's own AI tools through the same rights and confirmation rules (umbrella R17).
- **FR-093**: AI MUST be used only where it handles language: understanding a request, explaining figures, drafting text, matching imported columns. Counting, scheduling, billing, eligibility and scoring MUST be done by fixed rules, so they cost nothing per use and give the same answer every time.
- **FR-094**: AI use MUST be measured per organisation and per feature, and count against the plan's monthly allowance (umbrella FR-079).
- **FR-095**: Every feature and agent in this record MUST meet its acceptance scenarios and this record's success criteria before sign-up opens to outside gyms. This extends umbrella FR-024's Memberships gate to the whole Gym and Insights modules. Slices may ship to BJJ Éire and internal test organisations earlier.

### Key Entities

- **Feature setting**: an organisation's switch for each feature and agent: off, on for every location, or on for chosen locations (Gym features only); who changed it, when. Plan entitlements live with the plan in the control plane.
- **Member**: extends the athlete's record in the organisation: plans, payer, family links, waiver, rank. New: `specs/database-contracts/member.md`.
- **Membership plan and membership**: as in the umbrella, plus drop-in and free plans, and billing off or on.
- **Payer and family**: one payer linked to the members they pay for.
- **Invoice, payment, discount, refund**: billing records, each in one location's currency.
- **Class, class session, timetable**: a recurring class, its dated sessions, capacity and booking rules.
- **Booking and waitlist entry**: a place in a session or a private lesson; no-show and late-cancel state.
- **Attendance**: one member at one session, how they checked in, and any override.
- **Belt system, rank, requirement, promotion**: the organisation's ranks and the locations that use each system, what each needs, and each member's awarded ranks.
- **Sale and till day**: a front-desk sale's items and payment; a day's totals.
- **Check-in point and access event**: a front-desk tablet, code reader or the app, and each entry or refusal.
- **Member health**: a member's label, reasons and the date it was worked out. A member's opt-out is kept on the member.
- **Forecast**: a month-by-month projection to the financial year end (an organisation setting), its range, its inputs and the date it was made.
- **Report schedule**: a saved report, who receives it and when.
- **AI conversation, AI action record, AI usage**: as in the umbrella, with the feature each belongs to.

## Success Criteria _(mandatory)_

### Measurable Outcomes

- **SC-001**: A single-location gym can apply Essentials, add a plan and a timetable and check in its first member within 30 minutes of first sign-in.
- **SC-002**: An owner can switch any feature on or off in under one minute, and staff and members see the change within one minute.
- **SC-003**: In acceptance tests, every switched-off feature is absent from menus, member pages and the app, and every request to it is refused: zero leaks.
- **SC-004**: A member checks in in under 5 seconds at a tablet or by code, and front desk completes a two-item sale in under 30 seconds.
- **SC-005**: The dashboard opens in under 3 seconds for an organisation of 20,000 members and 200 locations, and every figure matches its list.
- **SC-006**: For organisations with at least 12 months of billing, actual revenue for the next 3 months falls within the forecast's range at least 80% of the time.
- **SC-007**: At least 60% of members who cancel had been labelled drifting at least 14 days before they cancelled, measured over 90 days.
- **SC-008**: At least 80% of plain-language report questions in the test set get the right figure first time, and every answer's figure matches the fixed report.
- **SC-009**: AI cost for an organisation on any plan with agents stays inside its allowance, and the average stays under 10% of that plan's price, so the umbrella's SC-009 margin still holds.
- **SC-010**: Every feature works in full with its agent off or the AI service down, proven by the acceptance suite run with AI disabled.
- **SC-011**: Zero promotions, refunds, cancellations or member messages made without a person's confirmation, proven by the AI safety tests on every release (umbrella SC-013).

## Acceptance Coverage _(mandatory)_

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: `bjjeire-tests/specs/features/gym.md` and `bjjeire-tests/specs/features/insights.md` (both new), and the existing `platform.md` for the features page.
- **T6 (bjjeire-tests)**: `#9200`–`#9206` (planned in `platform.md`), `#9210`–`#9213`, `#9220`, `#9221`, `#9230`–`#9233`, `#9235`, `#9240`–`#9244`, `#9250`, `#9252`, `#9260`, `#9261`, `#9270`, `#9273`, `#9280`–`#9283`, `#9290`–`#9293`, `#9300`, `#9301`, `#9310`, `#9311`, `#9320`, `#9321`, `#9324`, `#9330`–`#9333`. `#9291`'s journey is the spreadsheet export. The scheduled email, sent later in each recipient's own scope, stays T2.
- **Lower tiers only**: `#9214`, `#9215` (T2: billing rules against the payment provider's test mode); `#9222`, `#9223` (T2/T4: no-show sweep, offline tablet queue); `#9234` (T2: import mapping); `#9251`, `#9253` (T2: stock and till totals); `#9262` (T2: access log and attendance rule); `#9271`, `#9272` (T2/T4: multi-organisation sign-in, notifications); `#9302`, `#9312`, `#9313` (T1/T2: suggestion and what-if rules; AI quality tests are advisory, ADR-0005 pattern); `#9322` (T1: under-18 exclusion); `#9323` (T2: look-back count).

## Out of Scope

- Payroll, staff scheduling and accounting exports beyond spreadsheet files.
- Receipt printers, barcode scanners and cash drawers (FR-054).
- Native mobile apps in the App Store or Play Store (Q1). The members' app is an installable web app.
- Payment processors other than Stripe (Q2). FR-018 keeps the door open for them.
- Door hardware, keypads, fobs and unstaffed 24/7 access (Q3). A later record.
- Marketing tools: lead pipelines, SMS and email campaigns, website builders (umbrella Out of Scope).
- Curriculum video hosting. A requirement may link to a video elsewhere.
- AI that awards promotions, refunds, cancels, sends messages on its own or produces figures (FR-088, FR-091).
- AI scoring or profiling of children (FR-086).
- Per-organisation custom features. Every organisation runs the same product with features switched on or off.

## Assumptions

- "Plugins or feature flags" means switches the platform owns, not third-party code that gyms install. Every organisation runs the same version (umbrella assumption). Plan names, prices and which features each plan includes are a business decision made outside this spec.
- "Built agentically" means the features themselves act agentically for staff and members, as umbrella Story 8 and R17 already plan. It is read as a rule about cost too: fixed rules do the counting and deciding, and AI handles only language, so agents stay cheap enough for affordable plans (FR-093). The team may also use AI agents to build these features; that is how the repo already works (ADR-0010) and needs no requirement here.
- "More modern than Gymdesk" means: plain-language questions on every figure, agents in each feature, one screen for today, and a fast, light and dark interface (ADR-0031).
- The AI foundation (umbrella sub-record "AI foundation and staff assistant") is built before any agent in this record, and every agent here uses it.
- Waivers, past-due policy, member data export and deletion follow the umbrella and ADR-0019.
- Money and tax: prices include or exclude tax per the location's country, and the platform shows tax but does not file returns.
- Roles follow spec 007: owners see everything; managers act at their locations; coaches see attendance, belts and members but no money; front desk checks in, sells and books, but sees no reports with money.
- Deploy stays Flux / AKS / MongoDB unless an ADR says otherwise. Per-feature switches extend the plan-to-flag mapping in umbrella R11 and probably need an ADR, because today's flags are per deployment, not per organisation and per feature.

## Open Questions

All three were answered by the owner on 2026-12-13 (see Clarifications).

- **Q1 (FR-074, Story 8)**: What kind of members' mobile app? **Answer**: an installable web app with the organisation's branding. Native store apps stay out of scope.
- **Q2 (FR-016, FR-018)**: Which payment processors and methods? **Answer**: Stripe only for now, with card, wallets, bank debit and in-person readers. The design must let other processors be added later. Bank debit and in-person readers extend ADR-0025; the plan decides whether that needs a new ADR.
- **Q3 (FR-063, Story 7)**: Door hardware or check-in only? **Answer**: check-in only for now. Door hardware is a later record.
