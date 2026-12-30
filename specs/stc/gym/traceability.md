# Traceability: gym

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT for slices S2, S3, S4, S6, S7 and S9: [specs/features/gym.md](../../features/gym.md).
Later slices stay in [specs/010-gym-management-insights/spec.md](../../010-gym-management-insights/spec.md).
A row's test path stays "—" until that slice writes the failing test.

| Issue | Layer | Test path | Implementation path |
| --- | --- | --- | --- |
| `#9210` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/membership/MemberManualPaymentIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/member/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/membership/` |
| `#9210` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9211` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingJoinIT.java`, `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingMethodsIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/membership/JoinServiceImpl.java` |
| `#9211` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/StripeProcessorTest.java`, `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/StripeLedgerEventsTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/StripeProcessor.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/StripeLedgerEvents.java` |
| `#9211` | T4 | `src/bjjeire-app/src/pages/__tests__/billing.integration.test.tsx` | `src/bjjeire-app/src/features/billing/components/join-form.tsx` |
| `#9211` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9212` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingFamilyIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingLedger.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/membership/JoinServiceImpl.java` |
| `#9212` | T4 | `src/bjjeire-app/src/pages/__tests__/billing.integration.test.tsx` | `src/bjjeire-app/src/features/billing/components/join-form.tsx` |
| `#9212` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9213` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingDiscountIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingLedger.java` |
| `#9213` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/InvoiceMathsTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/InvoiceMaths.java` |
| `#9213` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingMailTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingMail.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/Invoice.java` |
| `#9213` | T4 | `src/bjjeire-app/src/pages/__tests__/billing.integration.test.tsx` | `src/bjjeire-app/src/features/billing/components/discounts-panel.tsx` |
| `#9213` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9214` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingRunIT.java`, `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingPayNowIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingRun.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingLedger.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9214` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/RetryScheduleTest.java`, `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/RetrySchedule.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9215` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingHistoryIT.java`, `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/BillingLedgerIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingAdminController.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/MeBillingController.java` |
| `#9215` | T4 | `src/bjjeire-app/src/pages/__tests__/billing.integration.test.tsx` | `src/bjjeire-app/src/features/billing/components/billing-history-panel.tsx`, `src/bjjeire-app/src/features/billing/components/my-billing-panel.tsx` |
| `#9220` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9220` | T4 | `src/bjjeire-app/src/pages/__tests__/kiosk-page.integration.test.tsx`, `src/bjjeire-app/src/pages/__tests__/admin-gym-pages.integration.test.tsx` | `src/bjjeire-app/src/features/attendance/` |
| `#9220` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9221` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9221` | T4 | `src/bjjeire-app/src/pages/__tests__/kiosk-page.integration.test.tsx` | `src/bjjeire-app/src/features/attendance/components/refusals-section.tsx` |
| `#9221` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9222` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/NoShowIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingSettlement.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingSweep.java` |
| `#9223` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/kiosk-page.integration.test.tsx` | `src/bjjeire-app/src/features/kiosk/` |
| `#9230` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/BeltSystemIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9230` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/` (belt components), `src/bjjeire-app/src/pages/AdminBelts*Page.tsx` |
| `#9230` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9231` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/ReadinessTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/Readiness.java` |
| `#9231` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/components/readiness-panel.tsx` |
| `#9231` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9232` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9232` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/components/readiness-panel.tsx`, `member-belts.tsx` |
| `#9232` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9233` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/member-progress-page.integration.test.tsx` | `src/bjjeire-app/src/pages/MemberProgressPage.tsx`, `src/bjjeire-app/src/features/gym/components/progress-panel.tsx` |
| `#9233` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9234` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9235` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9235` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9240` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/BookingIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/timetable/ClassSessionGenerator.java` |
| `#9240` | T4 | `src/bjjeire-app/src/pages/__tests__/booking.integration.test.tsx` | `src/bjjeire-app/src/features/booking/components/member-bookings-panel.tsx` |
| `#9240` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9241` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/BookingIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingSettlement.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingListeners.java` |
| `#9241` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9242` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/LateRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/LateRules.java` |
| `#9242` | T2 | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/NoShowIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingSettlement.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingLedger.java` |
| `#9242` | T4 | `src/bjjeire-app/src/pages/__tests__/booking.integration.test.tsx` | `src/bjjeire-app/src/features/booking/components/booking-rules-form.tsx` |
| `#9242` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9243` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/PrivateLessonIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingMail.java` |
| `#9243` | T4 | `src/bjjeire-app/src/pages/__tests__/booking.integration.test.tsx` | `src/bjjeire-app/src/features/booking/components/private-slots-admin.tsx`, `src/bjjeire-app/src/features/booking/components/member-bookings-panel.tsx` |
| `#9243` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9244` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/booking/TrialIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/BookingSettlement.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/booking/TrialController.java` |
| `#9244` | T4 | `src/bjjeire-app/src/pages/__tests__/booking.integration.test.tsx` | `src/bjjeire-app/src/features/booking/components/trial-form.tsx`, `src/bjjeire-app/src/features/booking/components/class-list.tsx` |
| `#9244` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9250` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/pos/PosSaleIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/PosServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/SaleCompletion.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/BillingLedger.java` |
| `#9250` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/billing/StripeProcessorTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/billing/StripeProcessor.java` |
| `#9250` | T4 | `src/bjjeire-app/src/pages/__tests__/pos.integration.test.tsx` | `src/bjjeire-app/src/features/pos/components/sale-builder.tsx`, `src/bjjeire-app/src/features/pos/components/sale-view.tsx` |
| `#9250` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9251` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/pos/PosStockIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/order/PosOrderRecorder.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/order/OrderAdminServiceImpl.java` |
| `#9251` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-shop-orders.integration.test.tsx` | `src/bjjeire-app/src/features/merch-admin/components/admin-order-list.tsx`, `src/bjjeire-app/src/features/merch-admin/components/order-row-actions.tsx` |
| `#9252` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/pos/PosMemberSaleIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/PosServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/membership/MembershipServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/PosMail.java` |
| `#9252` | T4 | `src/bjjeire-app/src/pages/__tests__/pos.integration.test.tsx` | `src/bjjeire-app/src/features/pos/components/sale-view.tsx` |
| `#9252` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9253` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/pos/TillDayIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/TillDays.java` |
| `#9253` | T1 | `src/bjjeire-api/src/test/java/com/bjjeire/api/pos/TillMathsTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/pos/TillMaths.java` |
| `#9253` | T4 | `src/bjjeire-app/src/pages/__tests__/pos.integration.test.tsx` | `src/bjjeire-app/src/features/pos/components/close-till.tsx` |
| `#9260` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9260` | T2 | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9260` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9261` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9261` | T2 | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9261` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9262` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessLogIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/` |
| `#9270` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/member-app.integration.test.tsx` | `src/bjjeire-app/src/pages/MemberHomePage.tsx`, `src/bjjeire-app/src/features/member-app/` |
| `#9270` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9271` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/memberapp/MemberAppIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/memberapp/MemberAppServiceImpl.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/memberapp/ConfiguredAthleteOrganisationIndex.java` |
| `#9272` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/memberapp/MemberAppIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/memberapp/MemberAppNotifier.java`, `src/bjjeire-api/src/main/java/com/bjjeire/api/memberapp/MemberAppListeners.java` |
| `#9273` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/member-app.integration.test.tsx` | `src/bjjeire-app/src/features/member-app/components/member-app-nav.tsx`, `src/bjjeire-app/src/config/features.ts` |
| `#9273` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9330` | AI safety (owner) | — (slice S13) | — (slice S13) |
| `#9330` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9331` | AI safety (owner) | — (slice S13) | — (slice S13) |
| `#9331` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9332` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9332` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9333` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9333` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
