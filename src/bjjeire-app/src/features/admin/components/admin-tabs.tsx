import type { JSX } from 'react'
import { NavLink } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { cn } from '@/lib/cn'

const { tabs } = uiContent.admin

const tabClass =
  'rounded-md px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring-focus'
const activeClass = 'bg-accent-subtle text-accent'
const inactiveClass = 'text-fg-muted hover:bg-surface-solid hover:text-fg'

/**
 * The admin area's parts (#8005): the overview always, Competitions while BJJ
 * Éire competitions are on, Shop and Dashboard while merch is on, Accounts,
 * Locations, Payments and Staff while either is on. Each also needs a role that covers
 * it (#9103, FR-001a), so a coach sees no Shop tab. A tab stays marked on the
 * detail pages under it.
 */
export const AdminTabs = function AdminTabs(): JSX.Element {
  const competitions = useFeatureFlag('Competitions')
  const shop = useFeatureFlag('Merch')
  const gym = useFeatureFlag('Gym')
  const attendance = useFeatureFlag('Attendance')
  const facilityAccess = useFeatureFlag('FacilityAccess')
  const beltTracking = useFeatureFlag('BeltTracking')
  const dashboard = useFeatureFlag('Dashboard')
  const billing = useFeatureFlag('Billing')
  const booking = useFeatureFlag('Booking')
  const pointOfSale = useFeatureFlag('PointOfSale')
  const reporting = useFeatureFlag('Reporting')
  const attendanceAnalytics = useFeatureFlag('AttendanceAnalytics')
  const forecast = useFeatureFlag('RevenueForecasting')
  const memberInsights = useFeatureFlag('MemberInsights')
  const staff = useStaff()
  const either = competitions || shop
  const items = [
    {
      to: paths.admin.getHref(),
      label: tabs.overview,
      testId: AdminTestIds.TAB_OVERVIEW,
      end: true,
      shown: true,
    },
    {
      // Where the gym stands today (spec 010 slice S5): every role, while Dashboard is on.
      to: paths.adminDashboard.getHref(),
      label: tabs.dashboard,
      testId: AdminTestIds.TAB_DASHBOARD,
      end: false,
      shown: dashboard && mayUse(staff, 'dashboard'),
    },
    {
      to: paths.adminMembers.getHref(),
      label: tabs.members,
      testId: AdminTestIds.TAB_MEMBERS,
      end: false,
      shown: gym && mayUse(staff, 'members'),
    },
    {
      to: paths.adminPlans.getHref(),
      label: tabs.plans,
      testId: AdminTestIds.TAB_PLANS,
      end: false,
      shown: gym && mayUse(staff, 'plans'),
    },
    {
      to: paths.adminTimetable.getHref(),
      label: tabs.timetable,
      testId: AdminTestIds.TAB_TIMETABLE,
      end: false,
      shown: gym && mayUse(staff, 'timetable'),
    },
    {
      to: paths.adminAttendance.getHref(),
      label: tabs.attendance,
      testId: AdminTestIds.TAB_ATTENDANCE,
      end: false,
      shown: attendance && mayUse(staff, 'attendance'),
    },
    {
      to: paths.adminAccessLog.getHref(),
      label: tabs.accessLog,
      testId: AdminTestIds.TAB_ACCESS_LOG,
      end: false,
      shown: facilityAccess && mayUse(staff, 'accessLog'),
    },
    {
      to: paths.adminBelts.getHref(),
      label: tabs.belts,
      testId: AdminTestIds.TAB_BELTS,
      end: true,
      shown: beltTracking && mayUse(staff, 'belts'),
    },
    {
      to: paths.adminBeltsReadiness.getHref(),
      label: tabs.readiness,
      testId: AdminTestIds.TAB_READINESS,
      end: false,
      shown: beltTracking && mayUse(staff, 'beltReadiness'),
    },
    {
      // Discounts and billing rules (spec 010 slice S6): owners and managers, while Billing is on.
      to: paths.adminBilling.getHref(),
      label: tabs.billing,
      testId: AdminTestIds.TAB_BILLING,
      end: false,
      shown: billing && mayUse(staff, 'billing'),
    },
    {
      // Class lists, rules and private-lesson times (spec 010 slice S7): every role sees its part, while Booking is on.
      to: paths.adminBookings.getHref(),
      label: tabs.bookings,
      testId: AdminTestIds.TAB_BOOKINGS,
      end: false,
      shown: booking && mayUse(staff, 'bookings'),
    },
    {
      // The till (spec 010 slice S9): owners, managers and front desk, while Point of sale is on.
      to: paths.adminTill.getHref(),
      label: tabs.till,
      testId: AdminTestIds.TAB_TILL,
      end: false,
      shown: pointOfSale && mayUse(staff, 'till'),
    },
    {
      // Reports (spec 010 slice S10): owners and managers, while Reporting is on.
      to: paths.adminReports.getHref(),
      label: tabs.reports,
      testId: AdminTestIds.TAB_REPORTS,
      end: false,
      shown: reporting && mayUse(staff, 'reports'),
    },
    {
      // Attendance patterns (spec 010 slice S10): owners and managers, while Attendance analytics is on.
      to: paths.adminAttendanceAnalytics.getHref(),
      label: tabs.attendanceAnalytics,
      testId: AdminTestIds.TAB_ATTENDANCE_ANALYTICS,
      end: false,
      shown: attendanceAnalytics && mayUse(staff, 'reports'),
    },
    {
      // The revenue forecast (spec 010 slice S11): owners and managers, while Revenue forecasting is on.
      to: paths.adminForecast.getHref(),
      label: tabs.forecast,
      testId: AdminTestIds.TAB_FORECAST,
      end: false,
      shown: forecast && mayUse(staff, 'forecast'),
    },
    {
      // Member insights (spec 010 slice S12): owners, managers and coaches, while Member insights is on.
      to: paths.adminMemberInsights.getHref(),
      label: tabs.memberInsights,
      testId: AdminTestIds.TAB_MEMBER_INSIGHTS,
      end: false,
      shown: memberInsights && mayUse(staff, 'memberInsights'),
    },
    {
      to: paths.adminCompetitions.getHref(),
      label: tabs.competitions,
      testId: AdminTestIds.TAB_COMPETITIONS,
      end: false,
      shown: competitions && mayUse(staff, 'competitions'),
    },
    {
      to: paths.adminShop.getHref(),
      label: tabs.shop,
      testId: AdminTestIds.TAB_SHOP,
      end: false,
      shown: shop && mayUse(staff, 'shop'),
    },
    {
      // One account serves both parts, so its tools stay while either is on (#7030, ADR-0019).
      to: paths.adminAccounts.getHref(),
      label: tabs.accounts,
      testId: AdminTestIds.TAB_ACCOUNTS,
      end: false,
      shown: either && mayUse(staff, 'accounts'),
    },
    {
      // Locations serve both parts, so the tab stays while either is on (#9110).
      to: paths.adminLocations.getHref(),
      label: tabs.locations,
      testId: AdminTestIds.TAB_LOCATIONS,
      end: false,
      shown: either && mayUse(staff, 'locations'),
    },
    {
      // The merch sales dashboard, at /admin/shop/dashboard since the today screen took /admin/dashboard (spec 010 S5).
      to: paths.adminShopDashboard.getHref(),
      label: tabs.sales,
      testId: AdminTestIds.TAB_SALES,
      end: false,
      shown: shop && mayUse(staff, 'moneyFigures'),
    },
    {
      // Payment accounts serve both parts (spec 007 slice 6, #9120); owners only.
      to: paths.adminPayments.getHref(),
      label: tabs.payments,
      testId: AdminTestIds.TAB_PAYMENTS,
      end: false,
      shown: either && mayUse(staff, 'payments'),
    },
    {
      // Staff logins serve the whole admin area (spec 007, #9101); owners only.
      to: paths.adminStaff.getHref(),
      label: tabs.staff,
      testId: AdminTestIds.TAB_STAFF,
      end: false,
      shown: either && mayUse(staff, 'staff'),
    },
    {
      // Feature switches are the owner's, with competitions and merch on or off (#9200, #9205).
      to: paths.adminFeatures.getHref(),
      label: tabs.features,
      testId: AdminTestIds.TAB_FEATURES,
      end: false,
      shown: mayUse(staff, 'features'),
    },
  ].filter(item => item.shown)

  return (
    <nav
      aria-label={tabs.label}
      className="flex flex-wrap gap-1"
      data-testid={AdminTestIds.TABS}
    >
      {items.map(item => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.end}
          className={({ isActive }) =>
            cn(tabClass, isActive ? activeClass : inactiveClass)
          }
          data-testid={item.testId}
        >
          {item.label}
        </NavLink>
      ))}
    </nav>
  )
}
