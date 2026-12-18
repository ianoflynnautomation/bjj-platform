import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import {
  ALL_OFF,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import type { DashboardDrilldownDto, GymDashboardDto } from '@/types/insights'

const DASHBOARD = testApiUrl(API_ROUTES.dashboardAdmin)

/** Essentials: the dashboard with members, the timetable and attendance (spec 010 FR-005). */
export const DASHBOARD_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Attendance: true,
  Dashboard: true,
}

export function seedDashboard(dashboard: GymDashboardDto): void {
  server.use(http.get(DASHBOARD, () => HttpResponse.json(dashboard)))
}

export function seedDashboardError(): void {
  server.use(
    http.get(DASHBOARD, () =>
      HttpResponse.json(
        { type: 'urn:bjjeire:internal', status: 500 },
        { status: 500 }
      )
    )
  )
}

/**
 * Answers each figure's records. Records the query string each request sent, so a test can check the currency asked
 * for.
 */
export function seedDashboardFigures(
  byKey: Record<string, DashboardDrilldownDto>
): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    http.get(`${DASHBOARD}/figure/:key`, ({ params, request }) => {
      asked.push(new URL(request.url).searchParams)
      const drill = byKey[String(params.key)]
      return drill
        ? HttpResponse.json(drill)
        : HttpResponse.json(
            { type: 'urn:bjjeire:not-found', status: 404 },
            { status: 404 }
          )
    })
  )
  return asked
}

export function renderDashboardPage(
  flags: FeatureFlagsMap = DASHBOARD_ON
): ReturnType<typeof renderAdminRoute> {
  return renderAdminRoute(paths.adminDashboard.path, flags)
}
