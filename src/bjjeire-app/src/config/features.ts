import { paths } from '@/config/paths'
import type { FeatureFlagRequirement } from '@/features/feature-flags/client'
import {
  lazyWithPreload,
  type PreloadableComponent,
} from '@/lib/lazy-with-preload'

export interface FeatureConfig {
  flag: FeatureFlagRequirement
  path: string
  Component: PreloadableComponent
}

export const features = [
  {
    // BJJ Éire's own competitions (spec 006, #9006): the directory of other organisers' was retired.
    flag: 'Competitions',
    path: paths.competitions.path,
    Component: lazyWithPreload(() => import('@/pages/CompetitionsPage')),
  },
  {
    // BJJ Éire merch only (spec 006, #9007): the store directory was retired.
    flag: 'Merch',
    path: paths.shop.path,
    Component: lazyWithPreload(() => import('@/pages/ShopPage')),
  },
] as const satisfies readonly FeatureConfig[]

/**
 * Pages reached from a feature's landing page. They are never a navigation
 * entry or the default landing path. BJJ Éire competition pages sit under
 * /competitions and follow Competitions (#3015). Merch pages sit under
 * /shop and /admin/shop and follow Merch (#6026).
 */
export const featureSubRoutes = [
  {
    flag: 'Merch',
    path: paths.product.path,
    Component: lazyWithPreload(() => import('@/pages/ProductPage')),
  },
  {
    flag: 'Merch',
    path: paths.basket.path,
    Component: lazyWithPreload(() => import('@/pages/BasketPage')),
  },
  {
    flag: 'Merch',
    path: paths.checkout.path,
    Component: lazyWithPreload(() => import('@/pages/CheckoutPage')),
  },
  {
    flag: 'Merch',
    path: paths.checkoutComplete.path,
    Component: lazyWithPreload(() => import('@/pages/CheckoutCompletePage')),
  },
  {
    // The organiser's one admin area: it exists while either part it manages is on (#8001).
    flag: ['Competitions', 'Merch'],
    path: paths.admin.path,
    Component: lazyWithPreload(() => import('@/pages/AdminPage')),
  },
  {
    // The organiser's account tools serve the one account, so they stay while either part is on (#7030, ADR-0019).
    flag: ['Competitions', 'Merch'],
    path: paths.adminAccounts.path,
    Component: lazyWithPreload(() => import('@/pages/AdminAccountsPage')),
  },
  {
    // Locations serve both parts, so they stay while either is on (#9110).
    flag: ['Competitions', 'Merch'],
    path: paths.adminLocations.path,
    Component: lazyWithPreload(() => import('@/pages/AdminLocationsPage')),
  },
  {
    // Payment accounts serve both parts, so they stay while either is on (spec 007 slice 6, #9120).
    flag: ['Competitions', 'Merch'],
    path: paths.adminPayments.path,
    Component: lazyWithPreload(() => import('@/pages/AdminPaymentsPage')),
  },
  {
    // Staff logins serve the whole admin area, so they stay while either part is on (spec 007, #9101).
    flag: ['Competitions', 'Merch'],
    path: paths.adminStaff.path,
    Component: lazyWithPreload(() => import('@/pages/AdminStaffPage')),
  },
  {
    flag: ['Competitions', 'Merch'],
    path: paths.staffSignIn.path,
    Component: lazyWithPreload(() => import('@/pages/StaffSignInPage')),
  },
  {
    flag: ['Competitions', 'Merch'],
    path: paths.staffSignInLink.path,
    Component: lazyWithPreload(() => import('@/pages/StaffSignInLinkPage')),
  },
  {
    flag: 'Merch',
    path: paths.adminShop.path,
    Component: lazyWithPreload(() => import('@/pages/AdminShopPage')),
  },
  {
    // The sales and stock dashboard is the admin area's own tab, not a part of Shop (#8005).
    flag: 'Merch',
    path: paths.adminShopDashboard.path,
    Component: lazyWithPreload(() => import('@/pages/AdminShopDashboardPage')),
  },
  {
    flag: 'Merch',
    path: paths.adminShopProduct.path,
    Component: lazyWithPreload(() => import('@/pages/AdminShopProductPage')),
  },
  {
    flag: 'Competitions',
    path: paths.competition.path,
    Component: lazyWithPreload(() => import('@/pages/CompetitionPage')),
  },
  {
    flag: 'Competitions',
    path: paths.competitionSignUp.path,
    Component: lazyWithPreload(() => import('@/pages/SignUpPage')),
  },
  {
    flag: 'Competitions',
    path: paths.competitionSignUpComplete.path,
    Component: lazyWithPreload(() => import('@/pages/SignUpCompletePage')),
  },
  {
    flag: 'Competitions',
    path: paths.adminCompetitions.path,
    Component: lazyWithPreload(() => import('@/pages/AdminCompetitionsPage')),
  },
  {
    flag: 'Competitions',
    path: paths.adminSignUpsAwaitingPayment.path,
    Component: lazyWithPreload(
      () => import('@/pages/AdminSignUpsAwaitingPaymentPage')
    ),
  },
  {
    flag: 'Competitions',
    path: paths.adminCompetition.path,
    Component: lazyWithPreload(() => import('@/pages/AdminCompetitionPage')),
  },
  {
    // One account for competitions and merch: it stays while either is on (#7001, ADR-0019).
    flag: ['Competitions', 'Merch'],
    path: paths.accountProfile.path,
    Component: lazyWithPreload(() => import('@/pages/ProfilePage')),
  },
  {
    flag: 'Merch',
    path: paths.accountOrders.path,
    Component: lazyWithPreload(() => import('@/pages/AccountOrdersPage')),
  },
  {
    flag: 'Merch',
    path: paths.accountOrder.path,
    Component: lazyWithPreload(() => import('@/pages/AccountOrderPage')),
  },
  {
    flag: 'Competitions',
    path: paths.accountSignUps.path,
    Component: lazyWithPreload(() => import('@/pages/MySignUpsPage')),
  },
  {
    flag: 'MemberApp',
    path: paths.memberHome.path,
    Component: lazyWithPreload(() => import('@/pages/MemberHomePage')),
  },
  {
    flag: 'Gym',
    path: paths.memberTimetable.path,
    Component: lazyWithPreload(() => import('@/pages/MemberTimetablePage')),
  },
  {
    flag: 'Gym',
    path: paths.memberMembership.path,
    Component: lazyWithPreload(() => import('@/pages/MemberMembershipPage')),
  },
  {
    flag: 'BeltTracking',
    path: paths.memberProgress.path,
    Component: lazyWithPreload(() => import('@/pages/MemberProgressPage')),
  },
  {
    // Notifications while Member app is on, the insights opt-out while Member insights is on.
    flag: ['MemberApp', 'MemberInsights'],
    path: paths.memberSettings.path,
    Component: lazyWithPreload(() => import('@/pages/MemberSettingsPage')),
  },
  {
    flag: 'Billing',
    path: paths.join.path,
    Component: lazyWithPreload(() => import('@/pages/JoinPage')),
  },
  {
    flag: 'Billing',
    path: paths.joinComplete.path,
    Component: lazyWithPreload(() => import('@/pages/JoinCompletePage')),
  },
  {
    flag: 'Billing',
    path: paths.memberBilling.path,
    Component: lazyWithPreload(() => import('@/pages/MemberBillingPage')),
  },
  {
    flag: 'Booking',
    path: paths.memberBookings.path,
    Component: lazyWithPreload(() => import('@/pages/MemberBookingsPage')),
  },
  {
    flag: 'Booking',
    path: paths.trial.path,
    Component: lazyWithPreload(() => import('@/pages/TrialPage')),
  },
] as const satisfies readonly FeatureConfig[]

/** Shown when competitions and the shop are both off (#9163). Not flag-gated. */
export const UnavailablePage = lazyWithPreload(
  () => import('@/pages/UnavailablePage')
)

/** The retired directory's closure page (spec 006, #9002). Open whichever features are on. */
export const DirectoryClosedPage = lazyWithPreload(
  () => import('@/pages/DirectoryClosedPage')
)

/** Feature switches. Not behind Competitions or Merch: a gym can open them with both off (#9200). */
export const AdminFeaturesPage = lazyWithPreload(
  () => import('@/pages/AdminFeaturesPage')
)

/** Members, plans and the timetable. Mounted with competitions and merch off; the pages stay blank while Gym is off. */
export const AdminMembersPage = lazyWithPreload(
  () => import('@/pages/AdminMembersPage')
)

export const AdminMemberPage = lazyWithPreload(
  () => import('@/pages/AdminMemberPage')
)

export const AdminPlansPage = lazyWithPreload(
  () => import('@/pages/AdminPlansPage')
)

export const AdminTimetablePage = lazyWithPreload(
  () => import('@/pages/AdminTimetablePage')
)

/** Check-in. Mounted with the other features off; the page stays blank while Attendance is off. */
export const KioskPage = lazyWithPreload(() => import('@/pages/KioskPage'))

export const AdminAttendancePage = lazyWithPreload(
  () => import('@/pages/AdminAttendancePage')
)

export const AdminAccessLogPage = lazyWithPreload(
  () => import('@/pages/AdminAccessLogPage')
)

/** Belt set-up and readiness. Mounted with the other features off; the pages stay blank while Belt tracking is off (spec 010 slice S4). */
export const AdminBeltsPage = lazyWithPreload(
  () => import('@/pages/AdminBeltsPage')
)

export const AdminBeltsReadinessPage = lazyWithPreload(
  () => import('@/pages/AdminBeltsReadinessPage')
)

/**
 * The today screen. Mounted with the other features off; while Dashboard is off it sends a merch organiser on to
 * the sales dashboard, which used to live at this path (spec 010 slice S5).
 */
export const AdminDashboardPage = lazyWithPreload(
  () => import('@/pages/AdminDashboardPage')
)

/** Discounts and billing rules. Mounted with the other features off; the page stays blank while Billing is off (spec 010 slice S6). */
export const AdminBillingPage = lazyWithPreload(
  () => import('@/pages/AdminBillingPage')
)

/** Class lists, rules and private-lesson times. Mounted with the other features off; blank while Booking is off (spec 010 slice S7). */
export const AdminBookingsPage = lazyWithPreload(
  () => import('@/pages/AdminBookingsPage')
)

/** Reports. Mounted with the other features off; blank while Reporting is off (spec 010 slice S10). */
export const AdminReportsPage = lazyWithPreload(
  () => import('@/pages/AdminReportsPage')
)

/** Attendance patterns. Mounted with the other features off; blank while Attendance analytics is off (slice S10). */
export const AdminAttendanceAnalyticsPage = lazyWithPreload(
  () => import('@/pages/AdminAttendanceAnalyticsPage')
)

/** The revenue forecast. Mounted with the other features off; blank while Revenue forecasting is off (slice S11). */
export const AdminForecastPage = lazyWithPreload(
  () => import('@/pages/AdminForecastPage')
)

/** Member insights. Mounted with the other features off; blank while Member insights is off (slice S12). */
export const AdminMemberInsightsPage = lazyWithPreload(
  () => import('@/pages/AdminMemberInsightsPage')
)

/** The front desk's till. Mounted with the other features off; blank while Point of sale is off (spec 010 slice S9). */
export const AdminTillPage = lazyWithPreload(
  () => import('@/pages/AdminTillPage')
)
