import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import {
  ALL_OFF,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { STAFF_LOGINS_API } from '@/features/staff/testing/staff-test-helpers'
import { createPaginatedProducts } from '@/testing/factories/product.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  REPORT_KINDS,
  type ClassFillReportDto,
  type ForecastDto,
  type MemberHealthDto,
  type MemberInsightsDto,
  type MemberInsightsLookBackDto,
  type DashboardDrilldownDto,
  type GymDashboardDto,
  type PeakHoursDto,
  type ReportDrilldownDto,
  type ReportDto,
  type ReportKind,
  type ReportScheduleDto,
} from '@/types/insights'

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

// --- Reports and attendance analytics (slice S10) ---

const REPORTS = testApiUrl(API_ROUTES.reportAdmin)
const ANALYTICS = testApiUrl(API_ROUTES.attendanceAnalyticsAdmin)

/** Reporting with members, attendance and billing (spec 010 FR-005). */
export const REPORTS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Attendance: true,
  Billing: true,
  Reporting: true,
}

export const ANALYTICS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Attendance: true,
  AttendanceAnalytics: true,
}

function problem(status: number): Response {
  return HttpResponse.json({ type: 'urn:bjjeire:problem', status }, { status })
}

/**
 * Answers each report by kind, or 404 for a kind not given (its features off); records each query string. Also answers
 * the schedule list and the staff list with none, unless a test seeds them after.
 */
export function seedReports(
  byKind: Partial<Record<ReportKind, ReportDto>>
): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    ...REPORT_KINDS.map(kind =>
      http.get(`${REPORTS}/${kind}`, ({ request }) => {
        asked.push(new URL(request.url).searchParams)
        const report = byKind[kind]
        return report ? HttpResponse.json(report) : problem(404)
      })
    ),
    http.get(`${REPORTS}/schedule`, () => HttpResponse.json([])),
    http.get(STAFF_LOGINS_API, () =>
      HttpResponse.json(createPaginatedProducts([], 1, 1))
    )
  )
  return asked
}

/** Answers every drill-down with `drilldown`; records each query string. */
export function seedReportDrilldown(
  drilldown: ReportDrilldownDto
): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    http.get(`${REPORTS}/drilldown`, ({ request }) => {
      asked.push(new URL(request.url).searchParams)
      return HttpResponse.json(drilldown)
    })
  )
  return asked
}

/** Answers the export with `csv`; records each query string. */
export function seedReportExport(csv: string): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    http.get(`${REPORTS}/:report/export`, ({ request }) => {
      asked.push(new URL(request.url).searchParams)
      return new HttpResponse(csv, {
        headers: { 'Content-Type': 'text/csv; charset=UTF-8' },
      })
    })
  )
  return asked
}

/** Answers the schedule list, a save (201 with the body echoed) and a delete; records each saved body. */
export function seedReportSchedules(schedules: ReportScheduleDto[]): {
  saved: unknown[]
  deleted: string[]
} {
  const saved: unknown[] = []
  const deleted: string[] = []
  server.use(
    http.get(`${REPORTS}/schedule`, () => HttpResponse.json(schedules)),
    http.post(`${REPORTS}/schedule`, async ({ request }) => {
      const body = (await request.json()) as Record<string, unknown>
      saved.push(body)
      return HttpResponse.json(
        {
          id: 'd50000000000000000000599',
          createdBy: 'me',
          createdAt: '2026-05-31T00:00:00Z',
          ...body,
        },
        { status: 201 }
      )
    }),
    http.delete(`${REPORTS}/schedule/:id`, ({ params }) => {
      deleted.push(String(params.id))
      return new HttpResponse(null, { status: 204 })
    })
  )
  return { saved, deleted }
}

export function seedPeakHours(peak: PeakHoursDto | number): void {
  server.use(
    http.get(`${ANALYTICS}/peak-hours`, () =>
      typeof peak === 'number' ? problem(peak) : HttpResponse.json(peak)
    )
  )
}

/** Answers the class fill; records each query string. */
export function seedClassFill(
  report: ClassFillReportDto | number
): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    http.get(`${ANALYTICS}/classes`, ({ request }) => {
      asked.push(new URL(request.url).searchParams)
      return typeof report === 'number'
        ? problem(report)
        : HttpResponse.json(report)
    })
  )
  return asked
}

export function renderReportsPage(
  flags: FeatureFlagsMap = REPORTS_ON
): ReturnType<typeof renderAdminRoute> {
  return renderAdminRoute(paths.adminReports.path, flags)
}

export function renderAnalyticsPage(
  flags: FeatureFlagsMap = ANALYTICS_ON
): ReturnType<typeof renderAdminRoute> {
  return renderAdminRoute(paths.adminAttendanceAnalytics.path, flags)
}

// --- Revenue forecast (slice S11) ---

const FORECAST = testApiUrl(API_ROUTES.forecastAdmin)
const ORGANISATION = testApiUrl(API_ROUTES.organisationAdmin)

/** Revenue forecasting needs Billing (spec 010 FR-004). */
export const FORECAST_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Billing: true,
  RevenueForecasting: true,
}

/** Answers the forecast, or a problem status; records each query string. */
export function seedForecast(
  forecast: ForecastDto | number
): URLSearchParams[] {
  const asked: URLSearchParams[] = []
  server.use(
    http.get(FORECAST, ({ request }) => {
      asked.push(new URL(request.url).searchParams)
      return typeof forecast === 'number'
        ? problem(forecast)
        : HttpResponse.json(forecast)
    })
  )
  return asked
}

/** Answers a what-if with `answer`; records each body sent. */
export function seedForecastWhatIf(answer: ForecastDto): unknown[] {
  const sent: unknown[] = []
  server.use(
    http.post(FORECAST, async ({ request }) => {
      sent.push(await request.json())
      return HttpResponse.json(answer)
    })
  )
  return sent
}

/** Answers the organisation settings with the year end, and a save of it; records each body saved. */
export function seedOrganisationYearEnd(
  financialYearEnd = { month: 12, day: 31 }
): unknown[] {
  const saved: unknown[] = []
  const settings = {
    slug: 'bjjeire',
    name: 'BJJ Éire',
    contactEmail: 'desk@bjjeire.test',
    paymentMode: 'CENTRAL',
    financialYearEnd,
    version: 3,
  }
  server.use(
    http.get(ORGANISATION, () => HttpResponse.json(settings)),
    http.put(`${ORGANISATION}/financial-year-end`, async ({ request }) => {
      const body = (await request.json()) as {
        month: number
        day: number
        version: number
      }
      saved.push(body)
      return HttpResponse.json({
        ...settings,
        financialYearEnd: { month: body.month, day: body.day },
        version: 4,
      })
    })
  )
  return saved
}

export function renderForecastPage(
  flags: FeatureFlagsMap = FORECAST_ON
): ReturnType<typeof renderAdminRoute> {
  return renderAdminRoute(paths.adminForecast.path, flags)
}

// --- Member insights (slice S12) ---

const MEMBER_INSIGHTS = testApiUrl(API_ROUTES.memberInsightsAdmin)

/** Records each request for the organisation's locations list, which only an owner or a manager may read. */
export function trackLocationRequests(): URL[] {
  const urls: URL[] = []
  server.use(
    http.get(
      `${testApiUrl(API_ROUTES.organisationAdmin)}/location`,
      ({ request }) => {
        urls.push(new URL(request.url))
        return HttpResponse.json({ data: [], pagination: {} })
      }
    )
  )
  return urls
}

/** Member insights needs Attendance (spec 010 FR-004). */
export const MEMBER_INSIGHTS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Attendance: true,
  MemberInsights: true,
}

/** Answers the list, each member's health view by id (404 for any other), and the look-back. */
export function seedMemberInsights(
  insights: MemberInsightsDto,
  byMember: Record<string, MemberHealthDto> = {},
  lookBack?: MemberInsightsLookBackDto
): void {
  server.use(
    http.get(MEMBER_INSIGHTS, () => HttpResponse.json(insights)),
    http.get(`${MEMBER_INSIGHTS}/look-back`, () =>
      lookBack ? HttpResponse.json(lookBack) : problem(404)
    ),
    http.get(`${MEMBER_INSIGHTS}/member/:memberId`, ({ params }) => {
      const health = byMember[String(params.memberId)]
      return health ? HttpResponse.json(health) : problem(404)
    })
  )
}

export function renderMemberInsightsPage(
  flags: FeatureFlagsMap = MEMBER_INSIGHTS_ON
): ReturnType<typeof renderAdminRoute> {
  return renderAdminRoute(paths.adminMemberInsights.path, flags)
}
