# Database contract: memberHealth

One adult member's health label, its reasons and the labels they had before (spec 010 slice S12, `#9320`–`#9324`, ADR-0034). Worked out by fixed rules, never AI. Shown only to staff with `INSIGHTS_VIEW` (owner, manager, coach), never to the member.

**Collection**: `memberHealth`
**Java**: `com.bjjeire.api.memberhealth.MemberHealth`
**Seeder**: none. The nightly sweep writes it.
**API contract**: [../stc/insights/contract.yaml](../stc/insights/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `memberId` | `memberId` | string | Unique |
| `locationId` | `locationId` | string | The member's home location at the last run |
| `label` | `label` | enum \| absent | `thriving`, `steady`, `drifting`. Absent when the member opted out, or is no longer labelled (not active, no live membership, or Member insights or Attendance off at their location) |
| `optedOut` | `optedOut` | bool | The member opted out (`members.insightsOptOut`) at the last run that assessed them. `false` on a record whose label was ended (no label, not shown) |
| `reasons` | `reasons` | object[] | `{code, value, usual}`: attendance first, then risk signals, then positive signals. Empty when opted out. Codes: `attendanceDown`, `attendanceUsual`, `attendanceUp`, `missedBookings`, `failedPayments`, `frozen`, `noRecentPromotion`, `promotionReady`, `streak`, `longTenure`. `value` is check-ins a week, a count or weeks; `usual` is the member's usual check-ins a week or the organisation's usual weeks between promotions |
| `computedOn` | `computedOn` | date | The location's day of the run that wrote it |
| `history` | `history` | object[] | `{on, label}`, oldest first; `label` is `thriving`, `steady`, `drifting`, or `unlabelled` from the day the member stopped being labelled. Each day the label changed, over the last 26 weeks, plus the entry in force before them. Emptied when the member opts out |

The design record named `reasons` as `{code, detail}`. As built, `detail` is the two numbers `value` and `usual`, so the SPA writes the words from its own copy.

## Writers

- `MemberHealthSweep`, nightly at 04:00 UTC (`bjj-platform.member-health.sweep-cron`), once across instances (ShedLock `memberHealthSweep`, spec 008), at each open location where `MemberInsights` is on and `Attendance` is on there. It upserts each active member holding a live membership (trial, active, frozen, past due or cancelling) at those locations by `memberId`. It removes the record of a member under 18, or with no date of birth and a guardian or a payer who is not themselves (FR-078). A member who moved keeps their record, so their history carries over. A member no longer active or holding no live membership, or at a location where Member insights or Attendance is off, keeps their history for the look-back, loses `label` and `reasons`, and their history gains an `unlabelled` entry dated on that location's day. When Member insights applies at no location, the run still ends every label this way.
- The `MemberErased` listener removes the member's record.
- Switching Member insights off deletes nothing (ADR-0032).

## Readers

- `GET /api/v1/member-insights/admin`, `/member/{memberId}`, `/look-back`.
- The dashboard figure `membersDrifting`: records with `label` `drifting` at the locations in scope (metric catalogue, ADR-0034).

## Indexes

- `ux_member_health_member`: unique on `memberId`.
- `ix_member_health_location_label`: (`locationId`, `label`), for the list and the dashboard figure.
