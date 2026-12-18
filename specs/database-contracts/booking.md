# Database contract: bookings

A place in a class session or a private lesson, for a member or a trial visitor (spec 010 slice S7, `#9222`, `#9240`–`#9244`).

**Collection**: `bookings`
**Java**: `com.bjjeire.api.booking.Booking`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | ObjectId hex |
| `sessionId` | `sessionId` | string | The class session; absent for a private lesson |
| `privateSlotId` | `privateSlotId` | string | The private-lesson slot; absent for a class |
| `locationId` | `locationId` | string | The session's or slot's location |
| `startsAt` | `startsAt` | date | Copied from the session or slot when booked |
| `endsAt` | `endsAt` | date | Copied when booked; the end-of-class sweep reads it |
| `memberId` | `memberId` | string | Absent for a trial visitor |
| `prospect` | `prospect` | object | Trial visitors only: `name`, `email` as typed, and `emailKey` (trimmed, lower case) |
| `bookedBy` | `bookedBy` | string | `member`, `payer`, `staff` or `visitor` |
| `state` | `state` | string | `booked`, `waitlisted`, `cancelled`, `lateCancelled`, `attended`, `noShow` |
| `activeKey` | `activeKey` | string | Set only while `booked` or `waitlisted` (until the class is settled): the session and member, the session and `trial:` plus the email key, or `slot|` and the slot. Unique |
| `waitlistedAt` | `waitlistedAt` | date | When the booking joined the waitlist; the waitlist is ordered by it, then by `_id` |
| `creditMembershipId` | `creditMembershipId` | string | The class-pack membership a credit was taken from at booking; removed when the credit is given back |
| `rule` | `rule` | string | The cancellation rule shown when it was booked |
| `fee` | `fee` | int | A late-cancel or no-show fee, minor units in the location's currency |
| `feeInvoiceId` | `feeInvoiceId` | string | The invoice the fee was raised on; absent while Billing is off (collected by hand) |
| `payment` | `payment` | string | Private lessons only: `toPay`, `invoiced`, `free` (also after staff cancel a lesson whose invoice was voided) |
| `paymentInvoiceId` | `paymentInvoiceId` | string | Private lessons only: the `privateLesson` invoice |
| `convertedMemberId` | `convertedMemberId` | string | Trials only: the member the visitor became |
| `followUpSentAt` | `followUpSentAt` | date | Trials only: when the visitor was offered membership |
| `createdAt` | `createdAt` | date | |
| `cancelledAt` | `cancelledAt` | date | When it was cancelled or recorded as a no-show |
| `version` | `version` | long | Starts at 0; every move adds 1 |

## Indexes

| Name | Keys | Options |
|---|---|---|
| `ux_bookings_active_key` | `activeKey` | unique, partial: `activeKey` exists |
| `ix_bookings_session_state_waitlisted` | `sessionId`, `state`, `waitlistedAt` | |
| `ix_bookings_member_created` | `memberId`, `createdAt` desc | |
| `ix_bookings_state_ends` | `state`, `endsAt` | |
| `ix_bookings_prospect_location` | `prospect.emailKey`, `locationId` | partial: `prospect` exists |
