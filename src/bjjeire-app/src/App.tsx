import { Suspense, ViewTransition, type ReactElement } from 'react'
import {
  BrowserRouter as Router,
  Routes,
  Route,
  Navigate,
  useLocation,
} from 'react-router'
import Navigation from '@/components/layout/navigation'
import Footer from '@/components/layout/footer'
import { PageSuspenseFallback } from '@/components/layout/page-suspense-fallback'
import { legacyRedirects, paths } from '@/config/paths'
import { useScrollToPageStart } from '@/hooks/useScrollToPageStart'
import {
  AdminAccessLogPage,
  AdminAttendancePage,
  AdminBeltsPage,
  AdminBeltsReadinessPage,
  AdminDashboardPage,
  AdminFeaturesPage,
  AdminMemberPage,
  AdminBillingPage,
  AdminBookingsPage,
  AdminTillPage,
  AdminReportsPage,
  AdminAttendanceAnalyticsPage,
  AdminForecastPage,
  AdminMemberInsightsPage,
  AdminMembersPage,
  AdminPlansPage,
  AdminTimetablePage,
  DirectoryClosedPage,
  KioskPage,
  UnavailablePage,
  features,
  featureSubRoutes,
} from '@/config/features'
import {
  isRequirementEnabled,
  useFeatureFlagClient,
} from '@/features/feature-flags'
import '@/index.css'

export function AppRoutes(): ReactElement {
  // Flags are resolved before the first render (bootstrap → loadFeatureFlags).
  // The first paint is the final one, so a disabled route never mounts.
  const client = useFeatureFlagClient()

  const defaultPath =
    features.find(feature => isRequirementEnabled(client, feature.flag))
      ?.path ?? paths.unavailable.path

  return (
    <Routes>
      <Route
        path={paths.home.path}
        element={<Navigate to={defaultPath} replace />}
      />
      {[...features, ...featureSubRoutes].map(({ flag, path, Component }) => (
        <Route
          key={path}
          path={path}
          element={
            isRequirementEnabled(client, flag) ? (
              <Component />
            ) : (
              <Navigate to={defaultPath} replace />
            )
          }
        />
      ))}
      {/* Old directory links replace their entry, so Back skips them (#9002). Their query means nothing now. */}
      {legacyRedirects.map(({ from, to }) => (
        <Route key={from} path={from} element={<Navigate to={to} replace />} />
      ))}
      <Route
        path={paths.directoryClosed.path}
        element={<DirectoryClosedPage />}
      />
      <Route path={paths.unavailable.path} element={<UnavailablePage />} />
      <Route path={paths.adminFeatures.path} element={<AdminFeaturesPage />} />
      <Route path={paths.adminMembers.path} element={<AdminMembersPage />} />
      <Route path={paths.adminMember.path} element={<AdminMemberPage />} />
      <Route path={paths.adminPlans.path} element={<AdminPlansPage />} />
      <Route
        path={paths.adminTimetable.path}
        element={<AdminTimetablePage />}
      />
      <Route
        path={paths.adminAttendance.path}
        element={<AdminAttendancePage />}
      />
      <Route
        path={paths.adminAccessLog.path}
        element={<AdminAccessLogPage />}
      />
      <Route path={paths.adminBelts.path} element={<AdminBeltsPage />} />
      <Route
        path={paths.adminBeltsReadiness.path}
        element={<AdminBeltsReadinessPage />}
      />
      <Route
        path={paths.adminDashboard.path}
        element={<AdminDashboardPage />}
      />
      <Route path={paths.adminBilling.path} element={<AdminBillingPage />} />
      <Route path={paths.adminBookings.path} element={<AdminBookingsPage />} />
      <Route path={paths.adminTill.path} element={<AdminTillPage />} />
      <Route path={paths.adminReports.path} element={<AdminReportsPage />} />
      <Route
        path={paths.adminAttendanceAnalytics.path}
        element={<AdminAttendanceAnalyticsPage />}
      />
      <Route path={paths.adminForecast.path} element={<AdminForecastPage />} />
      <Route
        path={paths.adminMemberInsights.path}
        element={<AdminMemberInsightsPage />}
      />
      <Route path={paths.kiosk.path} element={<KioskPage />} />
      <Route path="*" element={<Navigate to={defaultPath} replace />} />
    </Routes>
  )
}

/** The check-in tablet is full screen: no site navigation and no footer. */
function AppChrome(): ReactElement {
  useScrollToPageStart()
  const kiosk = useLocation().pathname === paths.kiosk.path
  return (
    <div className="min-h-screen text-fg">
      {kiosk ? null : <Navigation />}
      <main className="grow">
        <ViewTransition>
          <Suspense fallback={<PageSuspenseFallback />}>
            <AppRoutes />
          </Suspense>
        </ViewTransition>
      </main>
      {kiosk ? null : <Footer />}
    </div>
  )
}

export default function App(): ReactElement {
  return (
    <Router>
      <AppChrome />
    </Router>
  )
}
