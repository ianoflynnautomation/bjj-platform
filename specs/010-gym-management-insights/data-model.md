# Data Model: Gym Management and Insights

All collections live in the tenant's own database (ADR-0022), so none carries an organisation id. Ids are 24-character hex ObjectIds. Money is integer minor units with an ISO currency taken from the location. Times are UTC instants. Local dates and times are stored with the location's time zone. Each collection gets a `specs/database-contracts/<entity>.md` file in the slice that creates it.

## Feature switches (S1)

### `featureSettings`

| Field | Type | Rules |
|---|---|---|
| `feature` | string, unique | A wire name from the `FeatureFlag` catalogue (`Gym`, `Booking`, `Billing`, `PointOfSale`, `FacilityAccess`, `MemberApp`, `Attendance`, `BeltTracking`, `Dashboard`, `Reporting`, `AttendanceAnalytics`, `RevenueForecasting`, `MemberInsights`) |
| `scope` | enum | `off`, `allLocations`, `chosenLocations`. Insights features allow only `off` and `allLocations` |
| `locationIds` | ObjectId[] | Present only for `chosenLocations`. Each must be an open location |
| `agent` | bool | The feature's agent switch (FR-009). Default `false` |
| `updatedBy`, `updatedAt` | staff login id, instant | Also written to `auditLog` |

**Entitlement** is not stored here. It comes from configuration now, and from the control plane later (research R2).

**State**: when an entitlement is withdrawn with data present, `readOnlyUntil` (instant) is set to 30 days later. Until then writes are refused; after it the feature is treated as `off`.

## Members and plans (S2)

### `members`
`athleteId` (platform identity, optional, unique when present) · `name` · `email` (optional, unique when present) · `phone` · `dateOfBirth` · `homeLocationId` · `payerId` · `waiver` {version, signedAt, signedBy} · `insightsOptOut` (bool, default false) · `importJobId` (optional) · `state` (`active`, `inactive`, `deleted`) · `createdAt`.
A child is any member under 18 on today's date. Erasure blanks personal fields, sets `state = deleted` and keeps the id for figures.

### `payers`
`memberId` (optional, when the payer trains) · `name` · `email` · `processorCustomerRefs` {processor → customer id} · `defaultPaymentMethodRef` · `memberIds` (the members they pay for). A member can be paid for by one payer at a time; either parent in a split family can book (spec edge case) through `guardianIds` on the member.

### `membershipPlans`
`name` · `kind` (`recurring`, `fixedTerm`, `classPack`, `dropIn`, `free`) · `locationIds` · `price` {amount, currency} per location · `period` (`week`, `month`, `year`) · `termPeriods` · `classCount` · `signUpFee` · `trialDays` · `accessWindows` [{locationId, weekday, from, to}] or `anyOpenHours` · `cancellation` {noticeDays} · `freeze` {allowed, maxWeeks} · `billingMode` (`processor` or `manual`, derived from Billing at the selling location) · `active`.

### `memberships`
`memberId` · `planId` · `soldAtLocationId` (decides who is paid, umbrella FR-021) · `startsOn` · `endsOn` · `state` (below) · `classesLeft` · `discountIds` · `nextBillingOn`.

**States**: `trial` → `active` ⇄ `frozen`; `active` → `pastDue` → `active` (paid) or `cancelled`; `active` → `cancelling` (notice running) → `cancelled`; `fixedTerm` and `classPack` → `ended`. Every transition publishes `MembershipChanged` (ids only, ADR-0017).

## Timetable (S2)

### `classes`
`locationId` · `name` · `discipline` (gi, no-gi, kids, open mat, other) · `coachIds` · `weekday` · `startsAt` (local time) · `durationMinutes` · `capacity` (optional) · `booking` (`off`, `optional`, `required`) · `bookingOpensDaysBefore` · `beltSystemIds` · `active`.

### `classSessions`
`classId` · `locationId` · `startsAt` (instant) · `endsAt` · `capacity` · `booked` (counter, conditional update) · `state` (`scheduled`, `cancelled`, `done`). Generated 8 weeks ahead by a once-only sweep. A one-off change (moved time, different coach) edits the session, not the class.

## Attendance and access (S3)

### `attendance`
`memberId` · `sessionId` (optional for an entry outside a class) · `locationId` · `at` · `sessionDate` (the local date of `at`) · `method` (`kiosk`, `code`, `app`, `rollCall`, `frontDesk`) · `opId` (unique) · `override` {by, reason}. Unique on (`memberId`, `sessionId`) when `sessionId` is present.

### `checkInPoints`
`locationId` · `kind` (`kiosk`) · `name` · `deviceTokenHash` · `tokenId` (unique; the token's id) · `pairedBy` · `revokedAt`. The raw token is not stored.

### `accessEvents`
`memberId` (optional, for an unknown code) · `checkInPointId` · `locationId` · `sessionId` (optional) · `at` · `outcome` (`allowed`, `refused`, `overridden`) · `reason` (`notCovered`, `outsideHours`, `pastDue`, `frozen`, `cancelled`, `unknownCode`) · `opId` (unique).

### `memberCodes`
`memberId` · `staticCodeHash` · `generation` · `revokedAt`. The rotating app code is computed, not stored (research R6).

### `accessSettings`
One document, id `access`. `countEntriesAsAttendance` (default false) · `pastDueRefuses` (default true) · `pastDueRefuseAfterDays` (default 7) · `version`. Absent means those defaults.

## Belt tracking (S4)

### `beltSystems`
`name` · `ranks` [{key, name, colour, stripes, order}] · `locationIds` (where it's used) · `kind` (`adult`, `kids`, `custom`) · `seedKey` (`adult`, `kids` on the provided systems, unique sparse, so they are written once) · `createdAt` · `version`. A rank a member holds cannot be removed.

### `rankRequirements`
`beltSystemId` · `step` {fromRank, fromStripe, toRank, toStripe} · `minClasses` · `minWeeksAtRank` · `minAge` · `curriculumItemIds` · `version`. Unique on (`beltSystemId`, `step.toRank`, `step.toStripe`); `from` is worked out from the system's order. Classes count from the day after the last promotion, at every location.

### `curriculumItems`
`beltSystemId` · `name` · `link` (optional, external video).

### `memberRanks`
`memberId` · `beltSystemId` · `rank` · `stripes` · `since` · `promotionId` (the promotion that set it; a move is conditional on it, so two promotions at once give one 409) · `readiness` {ready (bool), met [], missing [], computedAt} (a cache, recomputed on read, on `AttendanceRecorded` and after a promotion). Unique on (`memberId`, `beltSystemId`) (FR-035).

### `promotions`
`memberId` · `beltSystemId` · `fromRank`/`fromStripes` · `toRank`/`toStripes` · `on` · `byStaffId` · `locationId` (absent on an import) · `supersedes` (optional, unique sparse: a promotion is corrected once) · `source` (`coach`, `import`) · `recordedAt`. Immutable.

### `curriculumSignOffs`
`memberId` · `curriculumItemId` · `byStaffId` · `on`.

## Billing (S6)

### `invoices`
`payerId` · `locationId` · `lines` [{kind (`membership`, `signUpFee`, `privateLesson`, `lateFee`, `sale`), refId, memberId, description, amount, taxRate, taxAmount}] · `discounts` [] · `total` · `currency` · `issuedOn` · `dueOn` · `status` (`draft`, `open`, `paid`, `pastDue`, `void`, `refunded`, `partiallyRefunded`) · `attempts` [{at, outcome, failureCode}] · `nextAttemptOn`.

### `payments`
`invoiceId` · `processor` (`stripe`, `none`) · `method` (`card`, `wallet`, `sepaDebit`, `bacsDebit`, `achDebit`, `terminal`, `cash`, `bankTransfer`, `other`) · `amount` · `applicationFee` · `processorRef` · `status` (`pending`, `succeeded`, `failed`) · `at` · `recordedBy` (manual only).

### `refunds`
`paymentId` · `amount` · `reason` · `byStaffId` · `processorRef` · `status`.

### `discounts`
`name` · `kind` (`percent`, `amount`) · `value` · `periods` (null = for good) · `planIds` · `active`.

### `billingSettings`
Per location: `taxIncluded` · `taxRates` {itemKind → rate} · `retrySchedule` (days) · `pastDuePolicy` {refuseAfterDays} · `methods` (enabled methods). Organisation-wide: `financialYearEnd` (month and day, default 31 December).

## Booking (S7)

### `bookings`
`sessionId` (or `privateSlotId`) · `memberId` or `prospect` {name, email} · `bookedBy` (member, payer or staff) · `state` (`booked`, `waitlisted`, `cancelled`, `lateCancelled`, `attended`, `noShow`) · `waitlistPosition` · `createdAt`.

### `bookingRules`
Per location: `cancelWindowHours` · `lateRule` (`none`, `useCredit`, `fee`) · `lateFee` · `waitlistCutOffHours` · `trialLimit`.

### `privateSlots`
`coachId` · `locationId` · `startsAt` · `durationMinutes` · `price` · `state` (`open`, `held`, `booked`).

## Point of sale (S9)

### `sales`
`locationId` · `tillDayId` · `items` [{kind (`dropIn`, `classPack`, `membership`, `product`, `other`), refId, quantity, unitPrice, taxRate}] · `memberId` (optional) · `invoiceId` · `soldBy` · `at`.

### `tillDays`
`locationId` · `openedBy` · `openedAt` · `closedBy` · `closedAt` · `cardTotal` · `cashTotal` · `refunds` · `cashCounted` · `difference`.

### `posItems`
`locationId` · `name` · `price` · `taxRate` · `active` (drinks and other items that aren't merch products).

## Member app (S8)

### `pushSubscriptions`
`memberId` · `endpoint` (unique) · `keys` {p256dh, auth} · `kinds` {booking, waitlist, payment, promotion: bool} · `createdAt` · `lastFailureAt`. Contract: [push-subscription.md](../database-contracts/push-subscription.md).

### `notificationPreferences`
One document per member. `memberId` (unique) · `booking` · `waitlist` · `payment` · `promotion`. Absent means every kind is on for email. Contract: [notification-preference.md](../database-contracts/notification-preference.md).

### `memberAppDeliveries`
`id` is `kind:sourceId` (unique) · `at`. A second insert of the same id sends nothing. Contract: [member-app-delivery.md](../database-contracts/member-app-delivery.md).

## Insights (S5, S10–S12)

### `metricRollups`
`locationId` · `day` (or `month` once compacted) · `metric` (catalogue name) · `dimensions` {plan, item, method, classId, coachId, hour} · `value` · `version`. Unique on (`locationId`, `day`, `metric`, `dimensions`).

### `memberHealth`
`memberId` · `locationId` · `label` (`thriving`, `steady`, `drifting`) · `optedOut` · `reasons` [{code, value, usual}] (as built in S12; designed as {code, detail}) · `computedOn` · `history` [{on, label}] (last 26 weeks, for `#9323`; as built, `label` may be `unlabelled` from the day a member stopped being labelled). Contract: [member-health.md](../database-contracts/member-health.md).

### `forecasts`
`madeOn` · `locationIds` · `throughMonth` · `months` [{month, expected, low, high}] · `inputs` {churnRates, joinRates, historyMonths} · `whatIf` (optional, never persisted beyond the session).

### `reportSchedules`
`name` · `report` (catalogue definition and filters) · `recipientStaffIds` · `cadence` (`weekly`, `monthly`) · `day` · `lastSentAt`.

## Relationships

```text
payer 1─* member 1─* membership *─1 membershipPlan
member 1─* attendance *─1 classSession *─1 class *─1 location
member 1─* booking *─1 classSession
member 1─* memberRank *─1 beltSystem 1─* rankRequirement
member 1─* promotion
payer 1─* invoice 1─* payment 1─* refund
sale 1─1 invoice
checkInPoint 1─* accessEvent *─1 member
```

## Events (ids only, idempotent listeners; ADR-0017)

`FeatureSettingChanged`, `MembershipChanged`, `AttendanceRecorded`, `PromotionRecorded`, `PlaceFreed`, `BookingConfirmed`, `WaitlistPlaceOpened`, `InvoiceRaised`, `PaymentSucceeded`, `PaymentFailed`, `StockSold`, `MemberErased`. The members' app listens to `BookingConfirmed`, `WaitlistPlaceOpened`, `PaymentFailed` and `PromotionRecorded`. It does not listen to `PlaceFreed`.
