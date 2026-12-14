# Feature: Gym

**Status**: Living for members, plans and the timetable (spec 010 slice S2, `#9210`). Check-in, belts, billing, booking, the members' app, the till and the gym agents are not built. Design record: [specs/010-gym-management-insights/](../010-gym-management-insights/spec.md). Feature switches (`#9200`–`#9206`) stay in [platform.md](platform.md).
**Database**: `members` ([member.md](../database-contracts/member.md)), `payers` ([payer.md](../database-contracts/payer.md)), `membershipPlans` ([membership-plan.md](../database-contracts/membership-plan.md)), `memberships` ([membership.md](../database-contracts/membership.md)), `classes` ([class.md](../database-contracts/class.md)), `classSessions` ([class-session.md](../database-contracts/class-session.md)), `payments` ([payment.md](../database-contracts/payment.md)). The retired directory collection is [gym.md](../database-contracts/gym.md) and is not this feature.
**API**: `/api/v1/member/admin`, `/api/v1/membership-plan` and `/api/v1/membership-plan/admin`, `/api/v1/membership/admin`, `/api/v1/timetable` and `/api/v1/timetable/admin`, `/api/v1/me/membership`, `/api/v1/me/family`. Served surface: [specs/stc/gym/contract.yaml](../stc/gym/contract.yaml).
**SPA routes**: `/admin/members`, `/admin/members/:id`, `/admin/plans`, `/admin/timetable`. Shown while `Gym` is on. Plans and the timetable are the owner's and a manager's. The manual payment form is shown where `Billing` is off.
**Feature flags**: `Gym` gates every route above. Off everywhere is 404 ahead of authentication. Off at the location the request names is 404. `Billing` stays off for a hand-recorded payment.
**Acceptance**: `bjjeire-tests/specs/features/gym.md` (`#9210` planned)
**Requirements**: `bjjeire/requirements` · platform epic (`#9210` for this slice; later gym issues stay in the design record). Overlay: [specs/stc/gym/](../stc/gym/spec.md)

An organisation keeps its members, the plans they are on, and the classes it teaches. With Billing off, staff record money by hand. No card is taken.

## User Story 1 — Members and plans without online billing (P1)

1. **`#9210`**: **Given** Billing is off at the location, **When** staff add a member on a plan and record a cash payment, **Then** the member is active, the unpaid list includes them until the payment is recorded, the payment is cash with no processor, and no card is asked for.

A member's email is unique when present. With no email, the name and date of birth together are unique. Erasure blanks the personal fields and keeps the id. A coach or the front desk can see the member and cannot see the email, phone or date of birth. A manager sees only the locations they work at. The payer list includes only a payer linked to a member at a location the caller can reach, and the payer's email follows the same contact rule. Adding a member on a plan that does not open stores nothing, so the same email can be tried again.

A plan names its price at each location it is sold at. Opening a membership follows the plan: a trial while `trialDays` is set, otherwise active. A trial's `endsOn` is the first day after those days. A read on or after that day moves it to active. Cancelling a trial that has not ended finishes in one step, with no notice. Freeze, thaw, change and cancel follow the membership states. A direct cancel of an active membership finishes in one step when the plan has no notice, and waits in `cancelling` when it has. A fixed term or a class pack can end. Any other move is refused.

While Billing is off, opening a membership leaves a pending payment. Recording cash, a bank transfer or another hand method marks that payment succeeded. Recording a payment while Billing is on at the join location is refused, and nothing is sent to a processor.

## User Story 2 — The timetable for eight weeks (P1)

A class belongs to one location and names a weekday and a local start time. A once-only sweep writes one session for each occurrence in the next eight weeks, and a second copy of the API does not write them again. Changing one session does not change the class. Cancelling a session publishes that session's id. The public week view lists the location's sessions. The number of places booked moves only when the count still matches and the session is not full.

## Out of scope

Check-in, door access, belts, card billing, booking, the members' app, the till and insights figures. Switching a feature off does not delete what was recorded.
