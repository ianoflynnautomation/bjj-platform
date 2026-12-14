import { Suspense, ViewTransition, type ReactElement } from 'react'
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router'
import Navigation from '@/components/layout/navigation'
import Footer from '@/components/layout/footer'
import { PageSuspenseFallback } from '@/components/layout/page-suspense-fallback'
import { legacyRedirects, paths } from '@/config/paths'
import {
  AdminFeaturesPage,
  AdminMemberPage,
  AdminMembersPage,
  AdminPlansPage,
  AdminTimetablePage,
  DirectoryClosedPage,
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
      <Route path="*" element={<Navigate to={defaultPath} replace />} />
    </Routes>
  )
}

export default function App(): ReactElement {
  return (
    <Router>
      <div className="min-h-screen text-fg">
        <Navigation />
        <main className="grow">
          <ViewTransition>
            <Suspense fallback={<PageSuspenseFallback />}>
              <AppRoutes />
            </Suspense>
          </ViewTransition>
        </main>
        <Footer />
      </div>
    </Router>
  )
}
