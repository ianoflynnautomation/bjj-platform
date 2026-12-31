# Feature Specification: Tenant-Ready App

**Feature Branch**: `007-tenant-ready-app`

**Created**: 2026-12-04

**Status**: Implemented — living spec: [specs/features/platform.md](../features/platform.md) (`#9140`–`#9142`, `#9163`, `#9150`–`#9152`, `#9110`–`#9113`, `#9130`, `#9050`, `#9101`–`#9107`, `#9131`–`#9133`, `#9120`–`#9125`, `#9051`) and [specs/features/competitions.md](../features/competitions.md) (`#9160`–`#9162`). Sub-record 007 of the umbrella [specs/005-bjj-gym-platform/](../005-bjj-gym-platform/spec.md): FR-021, FR-022, FR-023, FR-025, FR-050, the identity half of FR-061, and Story 6 (`#9050`, `#9051`). Gated on [ADR-0021](../../docs/adr/0021-control-plane-second-deployable.md) to [ADR-0026](../../docs/adr/0026-runtime-spa-config-and-tenant-branding.md) and constitution amendment 1.5.0, all accepted. Ships to BJJ Éire, still the only organisation, on the EU estate.

**Input**: User description: none given with the command. This is the next step named by the umbrella plan (`specs/005-bjj-gym-platform/plan.md`, § Delivery: "007 Tenant-ready app: runtime config; staff issuer and roles; locations; Stripe Connect for existing competitions and merch; ShedLock; cache rules; tenant observability; `bjjeirecompetition` → `competition`; BJJ Éire migrated as organisation #1").

## Clarifications

### Session 2026-12-04

- Q: Does the platform take its fee on BJJ Éire's own payments? → A: Yes, the same rule as every organisation, with the fee set to 0% for now. BJJ Éire is not the platform: it becomes one affiliate's own way of organising tournaments, an ordinary organisation like any other. BJJ Éire will not exist as a separate product. The competitions feature is what any owner uses to host tournaments, and the shop is what any owner uses to sell merch.
- Q: What does the old competition address answer after the rename? → A: Nothing: it is removed in the same release. Nothing outside the site and `bjjeire-tests` calls it, and both change in the same release.
- Q: What should each staff role be allowed to do in competitions, the shop and the organisation's settings? → A: Owner: everything, including payment accounts, staff, locations and settings. Manager: competitions, sign-ups, results, products, orders and refunds at their locations, but not staff, locations or payment accounts. Coach: view competitions and sign-ups and record results; no shop, refunds or money figures. Front desk: view sign-ups and orders and mark orders dispatched; no competition edits, refunds or money figures.
- Q: Where will visitors reach the BJJ Éire organisation's site once BJJ Éire is no longer a separate product? → A: Keep "bjjeire" (today's name and address) as a placeholder. The new name will replace it once decided, so nothing may depend on the literal name or address.
- Q: How long should an operator's support access to an organisation last before it ends on its own? → A: 8 hours, and the owner can end it at any time.
- Q: Which staff roles may see athletes' personal details (email, phone, date of birth, address) on sign-up and order lists? → A: Owners and managers see all personal details. Coaches and front desk see only name, division, academy and team, plus, for front-desk dispatch, an order's delivery name, delivery address and items (confirmed by the owner: front desk posts orders).
- Q: Once the About page is removed in this migration, where should a visitor go when competitions and the shop are both unavailable? → A: A short page that only says the site is unavailable. No About story, and no About entry in the menu or site map.
- Q: While an operator has support access to an organisation, what should they be allowed to do? → A: Everything an owner can do. Every action is recorded.
- Q: Which organisation settings must be present for the site to start? → A: Name, public address and contact email. Logo and favicon may be absent.

## Terms

- **Organisation**: one customer of the platform, usually a gym chain or an affiliate. BJJ Éire becomes an ordinary organisation, the first and for now the only one: an affiliate's own way of organising tournaments. It has no special standing.
- **Location**: one gym of an organisation, at one address in one country, with its own time zone and currency.
- **Owner**: a person holding the organisation's super-user role. Today's single organiser becomes the first owner of the BJJ Éire organisation.
- **Staff**: managers, coaches and front desk, each with a role for the whole organisation or for chosen locations.
- **Staff login**: a sign-in the organisation creates and manages for its own staff. It is separate from the athlete sign-in.
- **Athlete sign-in**: the one platform-wide sign-in athletes use with every organisation. Today's BJJ Éire account sign-in becomes it.
- **Operator**: the people who run the platform itself (not BJJ Éire, which is an organisation on it). They are not staff of any organisation, and reach one only through a time-limited, recorded support grant. While a grant lasts, the operator can do everything an owner can do.
- **Payment account**: the organisation's own account with the payment provider, connected to the platform. Money is paid into it, never to the platform.
- **Platform fee**: the amount the platform keeps from each payment. One rule for every organisation; the rate is 0% for now.

## User Scenarios & Testing _(mandatory)_

Requirement ids are provisional, from `#9101`, in the platform epic. Spec 006 took `#9006`–`#9016`, which overlap ids the umbrella spec had reserved for its Story 2 (`#9010`–`#9015`); see Assumptions. This record reuses the umbrella's `#9050` and `#9051` for merch, and adds new ids from `#9101`.

### User Story 1 - Owners manage their own staff (Priority: P1)

An owner invites staff, gives each a role for the whole organisation or for chosen locations, and removes them when they leave. Staff sign in with their own staff login and can do only what their role allows, only at their locations. No organisation has to give anyone a Microsoft work account to run competitions or the shop.

**Why this priority**: Every later module (hosting competitions, memberships) needs gyms to run their own staff. Today there is one organiser account, which cannot work for a chain.

**Independent Test**: As an owner, invite a manager scoped to one location and a coach for the whole organisation. Each signs in with the login they were sent. The manager can manage only their location's sales; the coach can't open payment settings. Remove the coach: they can no longer sign in.

**Acceptance Scenarios**:

1. **`#9101`**: **Given** an owner, **When** they invite a person by email with a role (owner, manager, coach or front desk) for the whole organisation or for chosen locations, **Then** the person receives a sign-in link, sets up their own staff login, and from then on signs in with it
2. **`#9102`**: **Given** a staff member scoped to one location, **When** they open any staff page or call any staff route, **Then** they see and change only that location's records, and are refused with a clear reason anywhere else
3. **`#9107`**: **Given** a coach or front-desk login, **When** they view sign-ups, orders or an export, **Then** they see no athlete's email, phone, date of birth, profile gender or belt, no amount, platform fee or Stripe account, and no address other than, for front desk, an order's delivery address (only name, division, academy and team, and for front desk an order's delivery name, address and items), while an owner or manager sees all of them
4. **`#9103`**: **Given** a staff member, **When** they try something their role does not allow under FR-001a (for example, a coach opening the shop, a front-desk login editing a competition, or a manager managing staff), **Then** they are refused with a clear reason and nothing changes
5. **`#9104`**: **Given** an organisation with one owner, **When** anyone tries to remove or demote that owner, **Then** it is refused, because an organisation always keeps at least one owner
6. **`#9105`**: **Given** an owner removes a staff member or changes their role, **When** that person next acts, **Then** the change applies within one minute, and a removed person can no longer sign in
7. **`#9106`**: **Given** an operator needs to help an organisation, **When** the organisation's owner grants support access, **Then** the operator can do everything an owner can do for at most 8 hours, the owner can end it sooner at any time, every action is recorded, and the owner can see the record

---

### User Story 2 - An organisation has locations (Priority: P1)

An owner adds the organisation's gyms as locations, each with its address, country, time zone and currency, and changes or closes them. Dates and prices show in the location's own time zone and currency. Closing a location keeps its history.

**Why this priority**: Roles, payments and every later module are scoped to locations. BJJ Éire needs at least one location before anything can be scoped to it.

**Independent Test**: Add a second location in another country and time zone. A competition held there shows its start time in that location's time zone. Close the location: its past sign-ups and orders are still listed.

**Acceptance Scenarios**:

1. **`#9110`**: **Given** an owner, **When** they add a location with a name, address, country, time zone and currency, **Then** it is listed, can be chosen when scoping staff and selling, and its country is checked to be a real one (*note, 2026-12-30, confirmed by the owner:* the check is that the country is a real ISO code; the street and postcode are not checked against it, because strict checks refuse real addresses)
2. **`#9111`**: **Given** a location in a time zone other than Ireland's, **When** a visitor or staff member views a date that belongs to it (a competition day, a sign-up deadline), **Then** it is shown in that location's time zone, labelled as such
3. **`#9112`**: **Given** a location with past sign-ups and orders, **When** an owner closes it, **Then** nothing new can be sold there, and every past record, figure and athlete history stays visible
4. **`#9113`**: **Given** an owner creating a competition, **When** they choose the hosting location, **Then** the competition belongs to that location, uses its time zone and currency, and is paid to that location's account when the organisation pays per location

---

### User Story 3 - Money goes to the organisation's own payment account (Priority: P1)

The owner connects the organisation's own payment account, choosing one central account or one per location. Competition sign-ups and merch orders are then paid straight into the right account, minus the platform fee. Refunds and disputes are handled from that account. The platform never holds the organisation's money.

**Why this priority**: The platform cannot take a second organisation until money flows to each one. For BJJ Éire it moves its takings from the single account used today to its own.

**Independent Test**: Connect a test payment account, sign up for a competition and buy a product. Both payments land in the connected account with the fee shown. Refund one: the refund comes from the connected account.

**Acceptance Scenarios**:

1. **`#9120`**: **Given** an owner, **When** they connect the organisation's payment account (one central account, or one per location), **Then** the connection is confirmed, and the owner is shown the platform fee (0% for now) before anything is sold
2. **`#9121`**: **Given** a connected account, **When** a competitor pays for a sign-up, **Then** the payment goes to the account of the competition's location (or the central account), the platform fee is deducted, and the sign-up is confirmed only once the payment provider confirms it
3. **`#9051`**: **Given** a shopper, **When** they pay for an order, **Then** the payment goes to the organisation's account, stock falls, and the order appears in the organisation's dashboard
4. **`#9122`**: **Given** a paid sign-up or order, **When** staff with the right role refund it, **Then** the refund is paid from the account that received the payment, and the platform fee is handled as the payment provider's rules for that account allow
5. **`#9123`**: **Given** an organisation paying per location, **When** a location has no connected account, **Then** nothing can be sold at that location, and the owner is told why
6. **`#9124`**: **Given** an owner, a location manager and a coach, **When** each opens the sales figures, **Then** the owner sees every account's figures, the manager only their own location's, and the coach none
7. **`#9125`**: **Given** an organisation switching between a central account and accounts per location, **When** the owner confirms the switch, **Then** payments already taken stay with the account that received them, and new sales go to the new accounts

---

### User Story 4 - BJJ Éire's data becomes an ordinary organisation without losing anything (Priority: P1)

BJJ Éire's existing competitions, sign-ups, results, accounts, orders and products move into a BJJ Éire organisation, which from then on is just one organisation using the platform's competitions and shop. Athletes sign in exactly as before and see their full history. The organiser becomes its first owner.

**Why this priority**: FR-023 makes BJJ Éire the first organisation. Nothing is live in production yet, but the test dataset and every acceptance journey must survive the move unchanged.

**Independent Test**: Before the move, record the counts and a sample of competitions, sign-ups, results, medal histories, accounts and orders. After the move, the counts match exactly, every sampled record reads the same, an existing athlete signs in with the same sign-in and sees their history, and the organiser signs in as owner.

**Acceptance Scenarios**:

1. **`#9130`**: **Given** BJJ Éire's existing data, **When** the move to organisation #1 completes, **Then** every competition, division, sign-up, result, account, product and order is present and unchanged, and the counts match exactly
2. **`#9131`**: **Given** an athlete with a BJJ Éire account, **When** they sign in after the move, **Then** they use the same sign-in as before, see the same profile, sign-ups, medals and orders, and are not asked to register again
3. **`#9132`**: **Given** the organiser, **When** the move completes, **Then** they sign in to the BJJ Éire organisation as its owner with a staff login, and every admin task they had (competitions, sign-ups, results, shop, accounts, dashboard) still works
4. **`#9050`**: **Given** an organisation with Merch on, **When** an owner publishes products, **Then** they appear on that organisation's shop and belong to it
5. **`#9133`**: **Given** an athlete signed in with the platform athlete sign-in, **When** they use BJJ Éire, **Then** BJJ Éire holds only its own records about them, and the sign-in itself gives them no staff rights anywhere

---

### User Story 5 - One release serves every organisation, under its own name (Priority: P2)

The same release of the site serves BJJ Éire and, later, every organisation. Each organisation's site shows its own name and logo, and nothing on the platform says "BJJ Éire" unless the organisation is BJJ Éire. Changing them needs no new release. The About page is removed in this migration.

**Why this priority**: Needed before a second organisation, but BJJ Éire works without it.

**Independent Test**: Change the organisation's displayed name and logo in its settings. Within a few minutes the site shows them, with no new release.

**Acceptance Scenarios**:

1. **`#9140`**: **Given** an organisation's name and logo, **When** a visitor opens its site, **Then** the header, page titles and emails show that name and logo, and nothing says "BJJ Éire" unless the organisation is BJJ Éire. When no logo is set, the header shows the name with no image
2. **`#9141`**: **Given** a release, **When** it reaches two environments with different settings, **Then** each shows its own name and contact details, and its logo when one is set, from the same release, and neither needs a rebuild
3. **`#9142`**: **Given** the organisation's name, public web address or contact email is missing or invalid, **When** the site starts, **Then** it refuses to start with a clear error rather than showing the wrong organisation or a broken page. An absent logo or favicon does not stop the site
4. **`#9163`**: **Given** competitions and the shop are both switched off, or the switch list fails to load, **When** a visitor opens the home address, **Then** they see a short page at `/unavailable` that only says the site is unavailable. The menu and the site map have no About entry, and `/about` answers as an address that never existed

---

### User Story 6 - The platform stays correct when it runs on several copies (Priority: P2)

Scheduled work (releasing expired holds, sweeping unpaid orders, removing inactive accounts, clearing old financial records) happens exactly once however many copies of the app run. People never see stale private data. The operator can see each organisation's health on its own.

**Why this priority**: These faults are invisible with one organisation and one copy, and harmful at scale: a membership charged twice, a stock count minutes out of date.

**Independent Test**: Run several copies at once. Each scheduled job's effect happens once (one release of a lapsed hold, and one Stripe lookup). The hold sweep sends no mail. Change stock or a sign-up: the change is visible on the next read from any copy.

**Acceptance Scenarios**:

1. **`#9150`**: **Given** several copies of the app running, **When** a scheduled job falls due (for example, releasing an expired sign-up hold), **Then** its effect happens exactly once: one release and one Stripe lookup. The hold sweep sends no mail; the place is given back. A job that does send mail sends it from the one copy that runs
2. **`#9151`**: **Given** private or live data (a sign-up, an order, stock, an account), **When** it changes, **Then** the next read from any copy shows the change; only public listings may be served from a short-lived copy, as today
3. **`#9152`**: **Given** an organisation's environment, **When** it is slow or failing, **Then** the operator sees that organisation's errors and response times on their own, and no other organisation's figures change

---

### User Story 7 - Competitions are simply "competitions" (Priority: P3)

Competitions are the platform feature any owner uses to host tournaments, and the shop the feature any owner uses to sell merch. Inside the product and to programs that call it, they stop being "BJJ Éire competitions" and become simply "competitions". Visitors see no difference.

**Why this priority**: Sub-records 008 and 009 build hosting on this name. Visitors already see "Competitions".

**Independent Test**: Every competition page, sign-up and admin task works exactly as before. The old competition address is no longer served, and the published contract lists only the new address.

**Acceptance Scenarios**:

1. **`#9160`**: **Given** a visitor, competitor or organiser, **When** they use any competition page, sign-up or admin task, **Then** it works and reads exactly as before the rename
2. **`#9161`**: **Given** a program calling the old competition address, **When** the request arrives, **Then** it is answered as an address that never existed (removed in the same release, clarified 2026-12-04), and the published contract lists only the new address
3. **`#9162`**: **Given** the published list of feature switches, **When** a program reads it, **Then** the competitions switch is named for the module ("Competitions"), and the merch switch is unchanged

---

### Edge Cases

- **A staff member is also an athlete** (a coach who competes). They have a staff login and an athlete sign-in, kept separate. Neither grants the other's rights.
- **The last owner tries to leave.** Refused until another owner exists.
- **A staff member's locations are all closed.** They can sign in but see nothing to manage, with a message saying why.
- **An invitation is not accepted in time.** The link expires after 7 days; the owner can send a new one.
- **A staff member loses their sign-in device.** They use an emailed one-time link to sign in and set up a new device; the owner can also remove the old one.
- **A location is closed with a competition still to come.** Refused until the competition is moved, cancelled or finished.
- **A payment arrives for a location whose account was disconnected after the sale started.** The payment still goes to the account that took it; the owner is told the account needs reconnecting before new sales.
- **A refund for a payment taken before BJJ Éire connected its own account.** It comes from the account that received the original payment.
- **The payment provider sends the same event twice, or out of order.** It is applied once, in effect order, as today (ADR-0013).
- **A support grant expires or is ended mid-session** (8 hours, or the owner ends it). The operator's next action is refused. Until then they can do everything an owner can do.
- **The move to organisation #1 is interrupted.** It can be re-run without duplicating or losing anything.
- **Two copies of the app start a scheduled job at the same moment.** One runs it; the other skips.
- **Competitions and the shop are both unavailable.** The visitor sees `/unavailable`, a short page that only says the site is unavailable. There is no About page.
- **Logo or favicon is absent.** The site starts. The header shows the organisation's name with no image. A logo or favicon that is present but invalid stops the site.

## Requirements _(mandatory)_

### Functional Requirements

**Staff and roles (umbrella FR-022)**

- **FR-001**: Owners MUST be able to invite, re-invite, change and remove staff, giving each a role (owner, manager, coach, front desk) for the whole organisation or for chosen locations. The owner role MUST always cover every location and module and MUST NOT be limited.
- **FR-001a**: Each role MUST allow exactly the following, within its locations (an owner always has every location):

  | Role | Competitions | Shop | Money | Staff, locations, settings |
  |---|---|---|---|---|
  | Owner | Create, edit, publish, cancel; manage sign-ups; record results | Products, stock, orders, dispatch | Figures, refunds, payment accounts | Manage all |
  | Manager | Create, edit, publish, cancel; manage sign-ups; record results | Products, stock, orders, dispatch | Figures and refunds for their locations | None |
  | Coach | View competitions and sign-ups; record results | None | None | None |
  | Front desk | View sign-ups | View orders with their delivery name and address; mark dispatched | None | None |

  Anything not listed for a role MUST be refused.
- **FR-001b**: Athletes' personal details (email, phone, date of birth, postal and delivery address) MUST be shown only to owners and managers (managers for their locations) and to an operator acting under a support grant. Coaches and front desk MUST see only an athlete's name, division, academy and team, and front desk additionally an order's delivery name, delivery address and items, so it can post orders. Neither sees the athlete's profile gender or belt, or any amount, platform fee or Stripe account on a sign-up or an order (*confirmed by the owner, 2026-12-30*); the division, the flag that a profile no longer fits it, and the payment and refund status stay visible. The same limit MUST apply to exports and to every route, not only to screens.
- **FR-002**: An organisation MUST always keep at least one owner.
- **FR-003**: Staff MUST sign in with a staff login the organisation manages, using a passkey, with an emailed one-time link for the first sign-in and as the fallback. No staff password is stored.
- **FR-004**: A staff member MUST NOT see or change anything outside their role and their locations, on any page or route. Every refusal MUST say why.
- **FR-005**: Removing a staff member or changing their role MUST take effect within one minute.
- **FR-006**: Operators MUST reach an organisation only through a support grant the owner gives. While the grant lasts, the operator MUST be able to do everything an owner can do (clarified 2026-12-04). A grant MUST end on its own after 8 hours, and the owner MUST be able to end it sooner at any time. Every action taken under it MUST be recorded and visible to the owner. Operators MUST have no standing staff login. *Note (2026-12-12, slice 5 build; confirmed by the owner 2026-12-30):* to keep that last rule, an operator under a grant cannot grant or end support access, and cannot invite, change or remove staff logins (otherwise they could invite themselves as a standing owner); they can still read the staff list. Since spec 010 slice S1 they cannot use the feature switches either. The living spec `specs/features/platform.md` (`#9106`) records this.

**Locations (umbrella FR-025)**

- **FR-007**: Owners MUST be able to add, change and close locations, each with a name, address, country, time zone and currency.
- **FR-008**: Dates belonging to a location MUST be shown in its time zone, and its prices in its currency. Dates MUST be stored independently of any one time zone.
- **FR-009**: Closing a location MUST stop new sales there and MUST keep every past record visible. A location with a competition still to come MUST NOT be closed.
- **FR-010**: Each competition MUST belong to a hosting location the owner chooses.

**Payments (umbrella FR-021, Story 6)**

- **FR-011**: An owner MUST be able to connect the organisation's own payment account, as one central account or one account per location, and MUST be shown the platform fee before anything is sold.
- **FR-011a**: The platform fee MUST follow one rule for every organisation, with no exemptions (BJJ Éire included). Its rate MUST be set by the operator without a code change, and MUST be 0% until the operator sets another.
- **FR-012**: Competition sign-ups and merch orders MUST be paid into the connected account of the location that made the sale (or the central account), with the platform fee deducted. The platform MUST NOT hold the organisation's money.
- **FR-013**: A payment MUST be treated as confirmed only once the payment provider confirms it to the organisation's environment, as today (ADR-0013). A message that only claims a payment MUST confirm nothing.
- **FR-014**: Refunds MUST be paid from the account that received the payment. Disputes and payouts belong to that account.
- **FR-015**: A location without a connected account (in per-location mode) MUST NOT sell anything, and the owner MUST be told why.
- **FR-016**: Owners MUST see every account's figures; a manager MUST see only their own locations' figures; coaches and front desk MUST see none (FR-001a).
- **FR-017**: Switching between central and per-location accounts MUST need the owner's confirmation. Payments already taken MUST stay with the account that received them.

**BJJ Éire's data as an ordinary organisation (umbrella FR-023, FR-050, FR-061)**

- **FR-018**: BJJ Éire's competitions, divisions, sign-ups, results, accounts, products and orders MUST move into its organisation with no loss and no change; counts before and after MUST match exactly. The move MUST be repeatable without duplicates.
- **FR-019**: Existing athletes MUST keep signing in with the same sign-in, which becomes the platform-wide athlete sign-in, and MUST see their full history. No athlete MUST be asked to register again.
- **FR-020**: The athlete sign-in MUST grant no staff or operator rights anywhere. The organisation MUST hold only its own records about an athlete.
- **FR-021**: The organiser MUST become the BJJ Éire organisation's first owner, signing in with a staff login, with every admin task they have today still working. The BJJ Éire organisation MUST have no rights or standing that another organisation would not have.

**One release for every organisation (umbrella FR-020, ADR-0026)**

- **FR-022**: One release of the site MUST serve every organisation. Each organisation's name, logo and contact details MUST come from its own settings, and changing them MUST NOT need a new release.
- **FR-023**: No page, title or email MUST name BJJ Éire unless the organisation is BJJ Éire.
- **FR-024**: The site MUST refuse to start, with a clear error, when the organisation's name, public web address, or contact email is missing or invalid (clarified 2026-12-04). An absent logo or favicon MUST NOT stop the site. A logo or favicon that is present but invalid MUST stop the site.
- **FR-024a**: The organisation's name, public web address, contact email, sender name and logo, and the platform's own name and address, MUST come from settings. Logo and favicon MAY be absent. "BJJ Éire" and `bjjeire.com` are placeholders until the new name is decided; changing them MUST need only a settings change and a new address, not a code change (clarified 2026-12-04).
- **FR-024b**: The About page MUST be removed in this migration (clarified 2026-12-04). `/about` MUST answer as an address that never existed. The menu, the site map and the directory closure page MUST NOT link to it. The home address and an unknown address MUST lead to the first of Competitions or Shop that is switched on, and otherwise to `/unavailable`. `/unavailable` MUST only say the site is unavailable, MUST carry no organisation story, and MUST NOT appear in the site map. The same page MUST be used when the switch list fails to load.

**Correct on several copies (umbrella R0)**

- **FR-025**: Every scheduled job MUST take effect exactly once, however many copies of the app run.
- **FR-026**: Private and live data MUST NOT be served from a cache. Only public listings MAY be served from a short-lived cache, as today.
- **FR-027**: The operator MUST be able to see each organisation's errors and response times separately.

**Naming (umbrella R11, ADR-0015)**

- **FR-028**: The competitions feature MUST be named "competitions" in the published contract and the feature switch ("Competitions"), with no change visible to visitors, competitors or organisers. The contract change MUST be recorded as an intended break (ADR-0002).
- **FR-029**: The old competition address MUST be removed in the same release, answering as an address that never existed. It MUST NOT stay as a second name for the new one (constitution: no second alias).

### Key Entities

- **Organisation settings**: name, public web address, contact email (all required to start), logo and favicon (optional), payment mode (central or per location), central payment account. New: `specs/database-contracts/organisation.md`.
- **Location**: name, address, country, time zone, currency, state (open or closed), payment account. New: `specs/database-contracts/location.md`.
- **Staff login**: the person's email and name, their role (owner, manager, coach or front desk, with the rights in FR-001a), their locations, their sign-in devices, invitation state. New: `specs/database-contracts/staff-login.md`.
- **Support grant**: which operator, granted by which owner, from and until when, and the record of actions taken. While it lasts, the operator can do everything an owner can do.
- **Competition, sign-up, product, order**: today's documents, each now belonging to a location (`bjjeire-competition.md`, `bjjeire-competition-registration.md`, `product.md`, `merch-order.md`).
- **Athlete account**: today's account (`specs/database-contracts/account.md`), keyed by the platform athlete sign-in.

## Success Criteria _(mandatory)_

### Measurable Outcomes

- **SC-001**: An owner can invite a staff member, and that person can sign in and start work, in under 5 minutes.
- **SC-002**: Zero cases of a staff member seeing or changing records outside their role or locations, proven by automated tests across every staff page and route on every release.
- **SC-003**: 100% of BJJ Éire's competitions, sign-ups, results, accounts, products and orders survive the move to organisation #1: counts match exactly, and every acceptance journey that passed before passes after.
- **SC-004**: 100% of payments taken after connection go to the organisation's own account, with the platform fee as shown to the owner (0% for now); the platform's own account receives none of the organisation's money.
- **SC-005**: With at least three copies of the app running, every scheduled job takes effect exactly once over a full day of operation.
- **SC-006**: A change to stock, a sign-up or an account is visible on the next read from any copy of the app.
- **SC-007**: An organisation's name and logo change on its site within 5 minutes of changing its settings, with no new release. A search of the code finds no user-visible "BJJ Éire" or `bjjeire.com` outside settings and test data.
- **SC-008**: Visitors, competitors and organisers notice no difference from the competition rename: every competition journey passes unchanged.
- **SC-009**: The About page is gone. `/about` is not a page, the menu and the site map do not list it, and when competitions and the shop are both unavailable the visitor sees only `/unavailable`, with no organisation story.

## Acceptance Coverage _(mandatory)_

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: `bjjeire-tests/specs/features/platform.md` (staff, locations, payments, branding), plus `competitions.md`, `shop.md`, `accounts.md` and `admin.md` for the journeys that must pass unchanged.
- **T6 (bjjeire-tests)**: `#9101`–`#9104`, `#9107`, `#9110`, `#9111`, `#9113`, `#9120`, `#9121`, `#9051`, `#9124`, `#9130`–`#9132`, `#9050`, `#9140`, `#9160`, `#9163`.
- **Lower tiers only**:
  - `#9105`, `#9106`, `#9112`, `#9122`, `#9123`, `#9125`, `#9133`: T2, authorization and data rules that need seeded edge states;
  - `#9141`, `#9142`: T3/T4 and a start-up check, since one stack runs one organisation;
  - `#9150`, `#9151`: T2 with several app instances against one database;
  - `#9152`: an operator check of the dashboards;
  - `#9161`, `#9162`: T2 and the contract gate.

## Assumptions

- **BJJ Éire's shape.** One location: Ireland, time zone `Europe/Dublin`, currency EUR, with one central payment account. More locations can be added later.
- **Nothing is live in production yet** (owner, 2026-12-03), and the environments are torn down for this work. The move to organisation #1 is proven on the test dataset; production runs it when an environment exists.
- **Platform fee.** One rule for every organisation, BJJ Éire included, at 0% until the operator sets a rate (clarified 2026-12-04). The rate itself is a business decision outside this spec.
- **BJJ Éire's role.** BJJ Éire is not the platform and has no special standing: it is an affiliate's way of organising tournaments, and will not exist as a separate product. Where the umbrella spec calls the operator "BJJ Éire staff" (`specs/005-bjj-gym-platform/spec.md`, Terms), that was superseded by this clarification and was corrected on 2026-12-30.
- **Single organisation.** This record does not add sign-up, plans, provisioning, other organisations or other regions (sub-record 008). The tenancy pieces it adds (locations, staff, payment accounts, branding) work for one organisation and are built so a second needs no code change.
- **Operators** keep the Microsoft work sign-in, but only for the control plane (ADR-0021); the support grant is the only way an operator reaches any organisation's environment. While the grant lasts they can do everything an owner can do, and every action is recorded (clarified 2026-12-04).
- **Visitors' addresses** for competitions (`/competitions/...`) and the shop stay as they are; only the program-facing address and internal names change. The About page is removed in this migration: `/about` is gone, and `/unavailable` is the page visitors see when competitions and the shop are both unavailable (clarified 2026-12-04).
- **Names are placeholders.** The site stays at its current address under the name "BJJ Éire" for now; both the organisation's and the platform's final names are still to be decided (clarified 2026-12-04). Code and internal names keep `bjjeire` until a rename is specified.
- **Requirement ids.** Spec 006's `#9006`–`#9016` overlap the umbrella's reservations for its Story 2 (`#9010`–`#9015`), which no code used. The umbrella's Story 2 ids moved to `#9173`–`#9178` on 2026-12-30.
- Deploy remains Flux / AKS / MongoDB, as ADR-0022 describes.
