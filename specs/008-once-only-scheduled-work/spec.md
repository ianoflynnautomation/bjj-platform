# Feature Specification: Once-only scheduled work

**Feature Branch**: `008-once-only-scheduled-work`

**Created**: 2026-12-05

**Status**: Draft. Records the practice for timed clean-ups when an organisation runs on several copies. The outcome already shipped as spec 007 `#9150` (living spec: [specs/features/platform.md](../features/platform.md)). This record does not ask for a second build of that outcome.

**Input**: User description: "why use this lock over redis or message queue what is the modern best practice for these tenants"

## User Scenarios & Testing *(mandatory)*

User stories are prioritized journeys. Each story is independently testable.

### User Story 1 - A person is affected once (Priority: P1)

An athlete or a buyer deals with one organisation. That organisation may run more than one copy of its site, all sharing the organisation's own data. When a timed clean-up falls due — an unpaid sign-up place given back, an inactivity warning, old payment details cleared — the person sees one outcome.

**Why this priority**: A second release, a second warning, or a second charge is the harm this practice exists to prevent. The outcome is already required (`#9150`). This story keeps that promise under the constraint below: the organisation does not take on a new shared service to keep it.

**Independent Test**: Run two copies of one organisation against its data. Let one unpaid sign-up hold fall due. The place is given back once. The person receives no second mail about that hold. Standing the organisation up did not add a shared service whose only job is to choose which copy runs the clean-up.

**Acceptance Scenarios** (one GitLab issue each, `#9170`, matching `specs/stc/platform/spec.md` when this record is accepted. The epic stays on that file's **Requirements** line. Ids are provisional; `bjjeire/requirements` does not have them yet):

1. **`#9170`**: **Given** two copies of one organisation sharing that organisation's data, **When** a timed clean-up falls due, **Then** its effect happens once, and the organisation is not running any extra shared service whose only purpose is to pick which copy does the work

---

### User Story 2 - One organisation's trouble stays its own (Priority: P1)

Each organisation is a separate customer. Its timed clean-ups belong to it. A slow, stopped, or busy organisation does not push another organisation's clean-ups late.

**Why this priority**: These organisations do not share each other's members, sign-ups, or orders. Their clocks must stay as separate as their data. A service that every organisation has to share in order to run a clean-up would couple them.

**Independent Test**: Two organisations are due a clean-up in the same window. Stop every copy of the first. The second organisation's clean-up still finishes in its usual window.

**Acceptance Scenarios**:

1. **`#9171`**: **Given** two organisations, each with its own data, **When** one organisation's copies are stopped or stuck in a clean-up, **Then** the other organisation's timed clean-up still finishes in the window it was due

---

### User Story 3 - A clock and a stream of events stay different jobs (Priority: P2)

Some work is a clock: a few clean-ups each day, the same ones, safe to attempt again. Some work is a stream: one payment confirmed, one mail to send, each handed on until it has been handled. The platform already hands events on that way. A clock is not turned into a stream, and a stream is not turned into a clock, because several copies are running.

**Why this priority**: The two shapes fail differently. A clock needs one copy to own the attempt until it finishes or gives up. A stream needs each event to be safe to deliver more than once. Using the stream's machinery for five daily clean-ups adds a service and still needs the clean-up to be safe to repeat. Using the clock's claim for every payment event would serialise work that should move independently.

**Independent Test**: Confirm a payment and let a hold expire in the same hour. The payment is handled by the existing event hand-off. The hold is handled by the timed clean-up. Each reaches one outcome. Neither path is rebuilt on the other.

**Acceptance Scenarios**:

1. **`#9172`**: **Given** an event the platform already hands on until it is handled (a confirmed payment, a mail to send), **When** a timed clean-up also falls due, **Then** the event still travels on that hand-off, the clean-up still runs as a timed claim on the organisation's own data, and each reaches a single outcome

---

### Edge Cases

- The copy that started a clean-up stops halfway. Another copy may take the clean-up only after the first copy's claim has ended. The person still sees one outcome: one place given back, one warning where the clean-up sends one, no second charge.
- Two copies reach the same clean-up at the same moment. One runs it. The other does not start a second run while the claim holds.
- A clean-up runs longer than its claim. The work itself must stay safe to finish twice, so a second copy that starts after the claim ends does not email, charge, or release a second time.
- A clean-up that sends mail sends it from the one copy that runs the clean-up. A clean-up that only gives a place back sends no mail, as the competitions rules already say.
- Adding the second organisation does not add a shared service for clean-ups, and does not make the first organisation's clean-ups wait on the second.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A timed clean-up for one organisation MUST take effect once, however many copies of that organisation run. This is the same promise as spec 007 `#9150`. A repeated attempt MUST NOT produce a second email, a second charge, or a second release.
- **FR-002**: The platform MUST decide which copy runs a timed clean-up using only data that organisation already keeps. It MUST NOT add a shared service whose only purpose is that decision.
- **FR-003**: One organisation's stopped copies, slow clean-up, or expired claim MUST NOT move another organisation's timed clean-up outside the window it was due.
- **FR-004**: Work that is one event at a time MUST stay on the hand-off the platform already uses for events (carried as an id, retried until handled, safe to handle twice). A timed clean-up MUST stay a claim on the organisation's own data. Neither MUST be rebuilt on the other because more than one copy is running.
- **FR-005**: If the copy running a clean-up stops, another copy MAY continue it only after the first claim has ended, and only with the same single outcome as FR-001.
- **FR-006**: The set of services an operator runs for one organisation MUST stay the same when a second copy of that organisation is added, and when a second organisation is added, as far as timed clean-ups are concerned.

### Key Entities

- **Organisation**: One customer. Its members, sign-ups, orders, and timed clean-ups stay in its own data. It does not share that data with another organisation.
- **Timed clean-up**: A clock-driven task for one organisation, such as giving back an unpaid place, warning an inactive account, or clearing old payment details. A handful run each day. Each is safe to attempt again.
- **Clean-up claim**: The note, kept with that organisation's own data, that one copy has started a named clean-up and until when. A second copy does not start the same clean-up while the claim holds. The stored shape already shipped with spec 007; this record does not change it (`specs/database-contracts/shed-lock.md`).
- **Event hand-off**: The existing path for one-off work (a payment confirmed, a mail to send). It carries an id, retries until the work has been handled, and is safe when the same event is handled twice. It is not a clean-up claim.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: With two copies of one organisation and one unpaid sign-up hold due, the place is given back once and the person receives no second mail about that hold.
- **SC-002**: Adding a second copy of an organisation, or a second organisation, adds no shared service whose only job is timed clean-ups. Both organisations' clean-ups finish in the same window they were due (the night or the hour already scheduled).
- **SC-003**: With one organisation's copies stopped, the other organisation's next clean-up still finishes inside its scheduled window.
- **SC-004**: When the copy running a clean-up stops halfway, the person still sees a single final outcome before the next time that same clean-up is due.

## Acceptance Coverage *(mandatory)*

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: none for this record. A visitor cannot see which arrangement stopped a duplicate. The visible outcome stays `#9150` on [specs/features/platform.md](../features/platform.md).
- **T6 (bjjeire-tests)**: no new scenarios. Do not add any until this record changes what a visitor or a public client can observe.
- **Lower tiers only**: `#9170` is the race already owned by `#9150` at T2, plus a review that the install adds no shared clean-up service (FR-002, FR-006). `#9171` is the separate-data rule, reviewed from the deployment, not a browser journey. `#9172` is a boundary review against the event hand-off already specified. No new test tier is required unless a later change breaks FR-001.

## Assumptions

- Spec 007 slice 3 already ships FR-001. The claim lives with the organisation's own data. This record explains why that practice stays, and what must not be added later. It is not a request to replace the claim.
- The alternatives considered were a shared cache and a message bus. A shared cache is the right tool when the platform already runs one for another reason and the claim is short and disposable. These organisations do not run one, a cache can forget a claim when it fails over, and a cache used by every organisation would tie their clean-ups together. That fails FR-002 and FR-003.
- A message bus is the right tool when the work is a stream of independent tasks that many workers should share, with retries and back-pressure. A bus delivers a task at least once; the worker still has to be safe to repeat. The platform already has that hand-off for events. Five timed clean-ups a day are a clock, not a stream. Putting them on a bus would add a service every organisation depends on, and would still need FR-001. That fails FR-002 and FR-004. A bus becomes a later decision if an organisation grows a real queue of independent tasks (many locations billing, many payments to share across workers). That volume is out of scope here.
- The practice this record keeps: for a few timed, repeatable clean-ups on several copies of one organisation that already has its own data, one copy claims the clean-up in that data, the clean-up stays safe to run twice, and no new service is added for the claim. Each organisation's claim stays in its own data, so organisations do not share a lock, a cache, or a bus.
- `#9170`–`#9172` are provisional platform ids, the next free block after spec 007's `#9163`. They are not created in `bjjeire/requirements` by this draft. The spec-to-check overlay is not updated until this record is accepted.
- A second organisation, locations, staff, and payments on the organisation's own account remain spec 007 slices 4–6. This record does not pull them forward.
- Deploy remains Flux / AKS / MongoDB unless an ADR says otherwise. The estate, the claim, and what is left undeployed are drawn in [architecture.md](architecture.md).
