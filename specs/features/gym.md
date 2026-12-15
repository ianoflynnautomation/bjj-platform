# Feature: Gym

**Status**: Living for members, plans, the timetable, check-in and access (spec 010 slices S2 and S3, `#9210`, `#9220`–`#9223`, `#9260`–`#9262`). No-shows (`#9222`) wait for booking. Belts, card billing, booking, the members' app, the till and the gym agents are not built. Design record: [specs/010-gym-management-insights/](../010-gym-management-insights/spec.md). Feature switches (`#9200`–`#9206`) stay in [platform.md](platform.md).
**Database**: `members` ([member.md](../database-contracts/member.md)), `payers` ([payer.md](../database-contracts/payer.md)), `membershipPlans` ([membership-plan.md](../database-contracts/membership-plan.md)), `memberships` ([membership.md](../database-contracts/membership.md)), `classes` ([class.md](../database-contracts/class.md)), `classSessions` ([class-session.md](../database-contracts/class-session.md)), `payments` ([payment.md](../database-contracts/payment.md)), `attendance` ([attendance.md](../database-contracts/attendance.md)), `checkInPoints` ([check-in-point.md](../database-contracts/check-in-point.md)), `accessEvents` ([access-event.md](../database-contracts/access-event.md)), `memberCodes` ([member-code.md](../database-contracts/member-code.md)), `accessSettings` ([access-settings.md](../database-contracts/access-settings.md)). The retired directory collection is [gym.md](../database-contracts/gym.md) and is not this feature.
**API**: `/api/v1/member/admin`, `/api/v1/membership-plan` and `/api/v1/membership-plan/admin`, `/api/v1/membership/admin`, `/api/v1/timetable` and `/api/v1/timetable/admin`, `/api/v1/me/membership`, `/api/v1/me/family`, `/api/v1/attendance`, `/api/v1/me/check-in`, `/api/v1/access`. Served surface: [specs/stc/gym/contract.yaml](../stc/gym/contract.yaml).
**SPA routes**: `/admin/members`, `/admin/members/:id`, `/admin/plans`, `/admin/timetable`, `/admin/attendance`, `/admin/access-log`, `/kiosk`. Members, plans and the timetable are shown while `Gym` is on. Plans and the timetable are the owner's and a manager's. The manual payment form is shown where `Billing` is off. Attendance is shown while `Attendance` is on, to an owner, a manager, a coach or the front desk. The access log is shown while `FacilityAccess` is on, to an owner or a manager. `/kiosk` is the tablet and hides the site navigation.
**Feature flags**: `Gym` gates the member, plan and timetable routes. `Attendance` gates check-in. `FacilityAccess` needs `Attendance` and gates the access log and the access policy. Off everywhere is 404 ahead of authentication. Off at the location the request names is 404. `Billing` stays off for a hand-recorded payment. Switching a feature off does not delete what was recorded.
**Acceptance**: `bjjeire-tests/specs/features/gym.md` (`#9210`, `#9220`, `#9221`, `#9260`, `#9261` planned)
**Requirements**: `bjjeire/requirements` · platform epic (`#9210`, `#9220`–`#9223` and `#9260`–`#9262` for these slices; later gym issues stay in the design record). Overlay: [specs/stc/gym/](../stc/gym/spec.md)

An organisation keeps its members, the plans they are on, and the classes it teaches. With Billing off, staff record money by hand. No card is taken.

## User Story 1 — Members and plans without online billing (P1)

1. **`#9210`**: **Given** Billing is off at the location, **When** staff add a member on a plan and record a cash payment, **Then** the member is active, the unpaid list includes them until the payment is recorded, the payment is cash with no processor, and no card is asked for.

A member's email is unique when present. With no email, the name and date of birth together are unique. Erasure blanks the personal fields and keeps the id. A coach or the front desk can see the member and cannot see the email, phone or date of birth. A manager sees only the locations they work at. The payer list includes only a payer linked to a member at a location the caller can reach, and the payer's email follows the same contact rule. Adding a member on a plan that does not open stores nothing, so the same email can be tried again.

A plan names its price at each location it is sold at. Opening a membership follows the plan: a trial while `trialDays` is set, otherwise active. A trial's `endsOn` is the first day after those days. A read on or after that day moves it to active. Cancelling a trial that has not ended finishes in one step, with no notice. Freeze, thaw, change and cancel follow the membership states. A direct cancel of an active membership finishes in one step when the plan has no notice, and waits in `cancelling` when it has. A fixed term or a class pack can end. Any other move is refused.

While Billing is off, opening a membership leaves a pending payment. Recording cash, a bank transfer or another hand method marks that payment succeeded. Recording a payment while Billing is on at the join location is refused, and nothing is sent to a processor.

## User Story 2 — The timetable for eight weeks (P1)

A class belongs to one location and names a weekday and a local start time. A once-only sweep writes one session for each occurrence in the next eight weeks, and a second copy of the API does not write them again. Changing one session does not change the class. Cancelling a session publishes that session's id. The public week view lists the location's sessions. The number of places booked moves only when the count still matches and the session is not full.

## User Story 3 — Members check in and attendance is recorded (P1)

1. **`#9220`**: **Given** a class on the timetable, **When** a member checks in by tablet, code or app, or a coach marks them on the roll, **Then** one attendance is recorded for that member and class, however many times they check in.
2. **`#9221`**: **Given** a member whose membership does not cover this location or class, or is past due under a refusing policy, **When** they check in, **Then** they are refused with the reason, and staff can override with a recorded reason.
3. **`#9223`**: **Given** the front-desk tablet loses its connection, **When** members keep checking in, **Then** check-ins are kept on the tablet and recorded without duplicates when it reconnects, and the tablet shows it is offline.

`#9222` (a booked member who does not check in is a no-show) is not built. It needs booking.

An owner or a manager pairs a tablet at one open location. The token is shown once and stored only as a hash. That token can check people in and can read today's classes and codes for its location. It cannot read the member list. A name is shown only when the member is let in, including after a staff override. Revoking the tablet refuses it from then on. A coach or the front desk can record attendance and can let someone in after a refusal, and the reason is required. The original refusal stays on the access event.

A check-in names a client `opId`. Sending that `opId` again returns the stored result and writes nothing. A different `opId` for the same member and class does not write a second attendance. A check-in time more than a day ago, or more than 30 seconds ahead, is refused. The app code is accepted for the current 30-second window and the window on either side.

While the tablet is offline it keeps an allowed check-in and refuses from the rules it last cached. A refusal is not queued. The cached rules refresh every five minutes while the tablet is online.

## User Story 7 — Access follows the membership (P3)

1. **`#9260`**: **Given** a member with an active membership covering this location and time, **When** they show their code at the tablet or check in in the app, **Then** they are let in and the entry is logged.
2. **`#9261`**: **Given** a member who is past due under a refusing policy, frozen, cancelled, or outside their allowed hours, **When** they try to enter, **Then** they are refused, and staff see why.
3. **`#9262`**: **Given** an owner, **When** they open the access log, **Then** they see each entry and refusal with member, check-in point and time, and a member's entries count as attendance where the owner chooses.

A plan covers the locations it is sold at. Several memberships: if any allows entry, the member is let in. Otherwise the strongest refusal is frozen, then cancelled, then past due, then outside the hours, then not covered. An active, trial or cancelling membership may enter. A frozen one is frozen. A cancelled or ended one is cancelled. A class pack with no classes left does not cover a class check-in, and this slice does not reduce the classes left.

Hours are the plan's windows for that location, weekday and local time, from included and to excluded, with no overnight window. `anyOpenHours`, or a plan with no windows, means no hour restriction. A past-due membership is refused when the owner has said so, on or after the next bill date plus the owner's number of days (7 when unset). A missing next bill date refuses immediately. The owner can turn that refusal off.

Every attempt is logged while Facility access is on at the location. Check-in still returns the reason when that switch is off, and turning it off does not delete the log. An entry that is not a class writes attendance only when the owner has chosen to count entries as attendance. That choice is off until the owner turns it on. Door hardware is not connected.

## Out of scope

Door hardware, no-shows until booking is on, belts, card billing, booking, the members' app, the till and insights figures. Switching a feature off does not delete what was recorded.
