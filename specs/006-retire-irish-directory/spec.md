# Feature Specification: Retire the Irish Directory

**Feature Branch**: `006-retire-irish-directory`

**Created**: 2026-12-03

**Status**: Implemented — living spec: [specs/features/platform.md](../features/platform.md) (overlay [specs/stc/platform/](../stc/platform/spec.md)). Was: Draft. Sub-record 006 of the umbrella [specs/005-bjj-gym-platform/](../005-bjj-gym-platform/spec.md) (Story 1, FR-001 to FR-004, SC-010). It ships on today's single deployment. It needs only a patch amendment to the constitution (1.4.1) that removes the retired packages from its lists (FR-013). No principle changes.

**Input**: User description: none given with the command. This is the next step named by the umbrella plan, `specs/005-bjj-gym-platform/plan.md` ("006 Retire the Irish directory … Can start now"), from the owner's request: "remove irish gyms, events and shops. keep bjjeire tournaments and merch."

## Terms

- **Irish directory**: the four read-only listings BJJ Éire keeps of other people's things:
  - **Gyms** (`/gyms`, epic `&1`);
  - **Events** (`/events`, epic `&2`);
  - the **competition directory**: other organisers' competitions on `/competitions` (epic `&3`, `#3001`–`#3005`);
  - the **store directory**: other Irish stores on `/shop` (epic `&4`, `#4001`–`#4007`).
- **BJJ Éire competitions**: the competitions BJJ Éire runs itself, with sign-up and payment (ADR-0015). They stay.
- **Merch**: BJJ Éire's own products on Shop (ADR-0016). It stays.
- **Academy**: the gym a competitor trains at, shown next to their name on competition pages and used for team points. Today it can be picked from the Gyms directory (`#5008`).
- **Archive**: a copy of the retired directory data, kept for the organiser and not shown on the site.

## User Scenarios & Testing _(mandatory)_

Requirement ids continue the umbrella's provisional `#9001`–`#9005` (the same issues, not new ones) and add `#9006` onward. The retired features' own ids are withdrawn, not reused (see Acceptance Coverage).

### User Story 1 - The site no longer shows the directory (Priority: P1)

Visitors no longer see gyms, events, other organisers' competitions or other stores anywhere on the site. Competitions shows only BJJ Éire competitions. Shop shows only BJJ Éire merch.

**Why this priority**: This is the change the owner asked for, and it's the smallest step that gives the site its new shape.

**Independent Test**: Open the site. The navigation has no Gyms or Events. Competitions lists only BJJ Éire competitions, and Shop lists only merch. No page shows a directory card.

**Acceptance Scenarios** (one GitLab issue each, provisional, matching `specs/stc/platform/spec.md` once that overlay exists. `bjjeire-tests` records the same issue on `Covers:`):

1. **`#9001`**: **Given** a visitor on any page, **When** they look at the navigation, **Then** there's no entry for Gyms or Events
2. **`#9003`**: **Given** published BJJ Éire competitions and merch, **When** a visitor opens Competitions or Shop, **Then** they see only BJJ Éire's own competitions or merch, and sign-up and checkout work as before
3. **`#9006`**: **Given** Competitions, **When** a visitor opens it, **Then** there's no list of other organisers' competitions and no search over them. The page shows BJJ Éire competitions, or its empty state when none are upcoming
4. **`#9007`**: **Given** Shop, **When** a visitor opens it, **Then** there's no list of other stores and no store search. The page shows merch, or its empty state when no products are published
5. **`#9008`**: **Given** a visitor opens the site's home address, **When** the site decides where to send them, **Then** they land on Competitions, Shop or About, whichever comes first among those switched on, never on a retired page

---

### User Story 2 - Old links and search results land somewhere useful (Priority: P1)

People have bookmarked gym and event pages, and search engines have indexed them. Following any old directory link leads to a short page explaining that the directory has closed, with links to Competitions and Shop, instead of an error.

**Why this priority**: Without it, every old link becomes a dead end, and search engines keep sending people there.

**Independent Test**: Visit `/gyms`, `/events`, `/stores` and a directory competition link. Each lands on the closure page. The site map no longer lists them.

**Acceptance Scenarios**:

1. **`#9002`**: **Given** an old link to Gyms, Events or Stores, or to anything under them, **When** a visitor follows it, **Then** they land on the closure page, which says the directory has closed and links to Competitions and Shop. They don't see an error page
2. **`#9009`**: **Given** an old link to Shop with a directory search or filter in it, **When** a visitor follows it, **Then** they land on Shop without the stale search, and see no error
3. **`#9005`**: **Given** the site map and the instructions to search engines, **When** they're read, **Then** they list only live pages, and the closure page is marked not to be indexed
4. **`#9010`**: **Given** the closure page, **When** a visitor opens it in any of the three themes (light, dark, competition) or on a phone, **Then** it's readable and its links work

---

### User Story 3 - Programs that called the directory are told it's gone (Priority: P2)

Anything that called the directory's data directly, such as scripts or other sites, gets a clear "gone" answer that names the closure, rather than an empty list or a generic error. After one release the routes are removed entirely, and the published contract no longer lists them.

**Why this priority**: The published contract is a promise (ADR-0002). Breaking it on purpose should be explicit and recorded, not silent.

**Independent Test**: Call each retired directory address. Each answers "gone" with an explanation. The published contract for the release lists none of them, and the contract check reports the break as intended.

**Acceptance Scenarios**:

1. **`#9004`**: **Given** a program calls a retired directory address (list, single item, or a write), **When** the request arrives, **Then** it gets a "gone" answer with an explanation that names the closure, and the published contract no longer lists those addresses
2. **`#9011`**: **Given** the list of switches the site publishes, **When** a program reads it, **Then** the switches for Gyms, Events, Stores, the competition directory and the two maps are no longer listed, and the switches for BJJ Éire competitions and Merch are unchanged

---

### User Story 4 - Competitors keep their academy (Priority: P1)

Competitors pick their academy (gym) when they fill in their profile, and today they pick it from the Gyms directory. Once the directory is gone, they can still choose or type their academy, and academies already saved on profiles and sign-ups are unchanged. Team points still group competitors from the same academy together.

**Why this priority**: Academy is shown on every competition page and decides team points. Losing it would break BJJ Éire competitions, which must keep working (FR-003 in the umbrella).

**Independent Test**: A competitor who picked "Gym X" from the directory before the change still shows "Gym X" on their profile and sign-ups. A new competitor can still choose or type an academy, and team points group them correctly.

**Acceptance Scenarios**:

1. **`#9012`**: **Given** a competitor whose saved academy was picked from the directory, **When** the directory is retired, **Then** their profile, sign-ups, competitor lists and team points still show the same academy name
2. **`#9013`**: **Given** a competitor filling in their profile, **When** they choose their academy, **Then** they type the academy name and are offered matching names that other competitors have already used. They can pick a suggestion or keep their own text, and "no academy" is still offered
3. **`#9014`**: **Given** an organiser correcting a sign-up's academy, **When** they save it, **Then** it's accepted on the same terms as a competitor's own choice

---

### User Story 5 - The directory's data is kept, not lost (Priority: P2)

Before anything is removed, a full copy of the directory's data (gyms, events, other organisers' competitions, stores) is archived for the organiser. Removing the directory from the site never deletes that data without an archive.

**Why this priority**: Years of collected listings may be useful later, for example to invite those gyms onto the platform. They can't be recovered once dropped.

**Independent Test**: After release, the organiser can find the archive with a count of each kind of listing matching what the site had before.

**Acceptance Scenarios**:

1. **`#9015`**: **Given** the release that retires the directory, **When** it's prepared, **Then** an archive of every gym, event, directory competition and store exists, and its counts match the live data at that moment
2. **`#9016`**: **Given** the archive exists and a later release confirms nothing reads the directory data, **When** the organiser removes the live copies, **Then** the archive remains and can be restored

---

### Edge Cases

- **BJJ Éire competitions and merch are both switched off in an environment.** The home address lands on About. The site never shows an empty navigation or a blank page. Production has no live users yet, so the change is built now and reaches production when competitions and/or merch are switched on there (Q2).
- **A competitor's saved academy points at a gym that no longer exists in the directory.** The saved name is shown as stored. No error, and nothing is blanked.
- **Two competitors typed the same academy slightly differently** ("Gym X" and "gym x "). Team points treat them as one academy where the name matches with case, spacing and accents ignored, the same as today's typed names.
- **A visitor has a directory page open when the release goes out.** Their next action leads to the closure page, not an error loop.
- **An old link includes a gym or event id or slug.** It goes to the closure page. No attempt is made to find a replacement.
- **Search engines crawl the old addresses after the change.** They get the closure page, marked not to index, so the entries drop out of results over time.
- **Test environments seeded with directory data.** Seeding no longer loads directory data. BJJ Éire competition, account, product and order seed data are unchanged.

## Requirements _(mandatory)_

### Functional Requirements

- **FR-001**: The site MUST NOT show Gyms, Events, the competition directory or the store directory anywhere: navigation, pages, search or home-page routing.
- **FR-002**: Every old directory address, and anything under it, MUST lead to the closure page. The closure page MUST link to Competitions and Shop and MUST be marked not to be indexed.
- **FR-003**: Shop MUST show only merch, and Competitions only BJJ Éire competitions. Each keeps its existing empty state.
- **FR-004**: The home address MUST lead to the first of Competitions, Shop or About that is switched on.
- **FR-005**: Retired directory addresses in the API MUST answer "gone" with an explanation for one release, and MUST then be removed. The contract change MUST be recorded as an intended break (ADR-0002) in the same change.
- **FR-006**: The published list of feature switches MUST drop the directory's switches (Gyms, Events, Stores, the competition directory, and the gym and event maps). The BJJ Éire competitions and Merch switches MUST be unchanged.
- **FR-007**: BJJ Éire competitions (set-up, sign-up, payment, refunds, results, leaderboard), merch (catalogue, basket, checkout, orders, dashboard), accounts and the organiser's admin area MUST behave exactly as before.
- **FR-008**: Academies already saved on profiles and sign-ups MUST keep their names. Team points MUST group competitors by academy as before.
- **FR-009**: Competitors MUST still be able to set or change their academy by typing its name, with suggestions drawn from academy names other competitors have already saved (matched with case, spacing and accents ignored), or choose "no academy". Suggestions MUST show only academy names, never who uses them. No hidden copy of the gym directory is kept for this.
- **FR-010**: Before the release removes the directory, a full archive of its data MUST be made and verified by count. The live copies MAY be removed only in a later release, after confirming nothing reads them.
- **FR-011**: The site map and search-engine instructions MUST list only live pages.
- **FR-012**: Seed data for every environment MUST no longer include directory data. All other seed data MUST be unchanged.
- **FR-013**: The repository's README MUST no longer describe the project as a directory of Irish gyms, events and stores. Its summary, end-user flow and examples MUST describe BJJ Éire competitions and merch only, with one line noting that the Irish directory was retired and why. The same MUST hold for the architecture overviews (`docs/architecture.md`, `specs/system-architecture.md`) The constitution's package list (principle II) and its list of public directory reads (principle V) MUST drop the retired features in a patch amendment (1.4.1). That amendment records the removal and no change of principle, with the migration line "in-flight specs no longer reference gym, event, store or the competition directory".

### Key Entities

- **Gym, Event, directory Competition, Store**: retired. Their database contracts (`specs/database-contracts/gym.md`, `bjj-event.md`, `competition.md`, `store.md`) are marked withdrawn. Their data moves to the archive.
- **Academy on an account and on a sign-up** (`specs/database-contracts/account.md`, `bjjeire-competition-registration.md`): keeps its stored name. Its link to a directory gym becomes historical only.
- **Closure page**: a new public page with no data of its own.

## Success Criteria _(mandatory)_

### Measurable Outcomes

- **SC-001**: 100% of old directory addresses checked (a list taken from the current site map, the navigation and each directory page pattern) land on the closure page, with no error page.
- **SC-002**: No BJJ Éire competition, sign-up, account, product or order is lost or changed by the release. Counts before and after match exactly.
- **SC-003**: Every competitor's academy shown on a competition page before the release is shown identically after it.
- **SC-004**: The archive's counts of gyms, events, directory competitions and stores match the live data at the moment it's taken.
- **SC-005**: Every acceptance test for BJJ Éire competitions, merch and accounts that passed before the release still passes after it.
- **SC-006**: Within one release of going live, the site map lists no retired page.
- **SC-007**: After the release, the README and architecture overviews mention gyms, events, stores and the competition directory only in the single line that records their retirement.

## Acceptance Coverage _(mandatory)_

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: `bjjeire-tests/specs/features/platform.md` (new: closure page, navigation, home routing), plus `competitions.md` and `shop.md` (the directory sections withdrawn). `gyms.md` and `events.md` are withdrawn.
- **T6 (bjjeire-tests)**: `#9001`, `#9002`, `#9003`, `#9005`–`#9010`, `#9012`, `#9013`.
- **Review only**: FR-013 and SC-007 (README and docs), checked by `/review` and the spec verifier, not by a test.
- **Lower tiers only**: `#9004`, `#9011` (T2: route answers and the switch list; the contract check proves the intended break), `#9014` (T2: an organiser write rule), `#9015`, `#9016` (operator run-book check, not product behaviour).
- **Withdrawn, ids kept with a note**: `#1001`–`#1016` (Gyms), `#2001`–`#2017` (Events), `#3001`–`#3005` (competition directory), `#4001`–`#4004`, `#4006`, `#4007` (store directory, including the Stores-to-Shop rename). `#5008` is amended by `#9013`. Their tests in this repository and in `bjjeire-tests` are removed in the same change as the code they cover. As built: `#4005` (the section is called Shop) stands, still tested by the navigation and content tests.

## Out of Scope

- Anything from the platform work (organisations, locations, staff logins, Stripe Connect, AI). Those are sub-records 007 onward.
- Renaming the BJJ Éire competitions package or routes to plain "competition". That's sub-record 007, in the same contract bump as the tenant routes.
- Inviting directory gyms onto the platform, or using the archive for marketing.
- Changes to the gitops and deploy repositories beyond removing the directory switches from their values. Those changes are listed as follow-ups.

## Assumptions

- The competition directory (other organisers' competitions) is retired along with gyms, events and stores, as the umbrella spec assumes.
- "Gone" answers last one release before the routes are removed, because nothing outside the BJJ Éire site and `bjjeire-tests` is known to call them.
- Production has no live users yet (owner, 2026-12-03), so there's no traffic to migrate. The closure page and "gone" answers protect bookmarks and search entries from the earlier public site.
- The archive is kept indefinitely in the same cloud storage account as today's images, readable only by the organiser and operators.
- The closure page's wording follows the existing copy rules (`ui-content.ts`) and works in all three themes.
- BJJ Éire is still the only organisation. Nothing here depends on the platform work.

## Open Questions

Both were answered by the owner on 2026-12-03.

- **Q1 (FR-009, `#9013`)**: How do competitors choose an academy once the Gyms directory is gone? **Answer**: they type it, with suggestions from academy names other competitors have already used. There's no hidden gym list. This amends `#5008`.
- **Q2 (Edge cases, FR-004)**: Should the release wait until BJJ Éire competitions and merch are switched on in production? **Answer**: yes. Nothing is in production yet, so the change is built now and reaches production along with competitions and/or merch. Gitops values for production drop the directory switches in the same follow-up.
