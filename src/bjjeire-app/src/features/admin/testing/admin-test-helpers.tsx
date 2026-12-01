import { Suspense } from 'react'
import { http, HttpResponse } from 'msw'
import { AppRoutes } from '@/App'
import { API_ROUTES } from '@/config/api-routes'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { RouterProbe } from '@/testing/router-probe'
import { testApiUrl } from '@/testing/seed-helpers'
import { createPaginatedAdminRegistrations } from '@/testing/factories/registration.factory'
import type { OrderAdminSummaryDto } from '@/types/orders'
import type {
  AdminRegistrationDto,
  BjjEireCompetitionAdminSummaryDto,
} from '@/types/registrations'

export const ORDER_SUMMARY_API = testApiUrl(`${API_ROUTES.ordersAdmin}/summary`)
export const COMPETITION_SUMMARY_API = testApiUrl(
  `${API_ROUTES.bjjEireCompetitionsAdmin}/summary`
)
export const SIGN_UPS_ADMIN_API = testApiUrl(
  `${API_ROUTES.bjjEireCompetitionsAdmin}/registration`
)

export const ALL_OFF: FeatureFlagsMap = {
  BjjEvents: false,
  Gyms: false,
  Competitions: false,
  Stores: false,
  GymsMap: false,
  EventsMap: false,
  BjjEireCompetitions: false,
  Merch: false,
}

export const BOTH_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  BjjEireCompetitions: true,
  Merch: true,
}

/** The first render of a lazy page waits for its chunk, which can pass the 1 s default on a busy run. */
export const LAZY_PAGE = { timeout: 5000 }

export interface Requests {
  urls: URL[]
  authorization: (string | null)[]
}

function answer(url: string, respond: () => Response): Requests {
  const requests: Requests = { urls: [], authorization: [] }
  server.use(
    http.get(url, ({ request }) => {
      requests.urls.push(new URL(request.url))
      requests.authorization.push(request.headers.get('Authorization'))
      return respond()
    })
  )
  return requests
}

export function seedOrderSummary(summary: OrderAdminSummaryDto): Requests {
  return answer(ORDER_SUMMARY_API, () => HttpResponse.json(summary))
}

export function seedCompetitionSummary(
  summary: BjjEireCompetitionAdminSummaryDto
): Requests {
  return answer(COMPETITION_SUMMARY_API, () => HttpResponse.json(summary))
}

/** One feature's summary answers 500, as a database outage would. */
export function seedSummaryError(url: string): Requests {
  return answer(url, () =>
    HttpResponse.json(
      { type: 'urn:bjjeire:internal-error', status: 500 },
      { status: 500 }
    )
  )
}

export function seedSignUpsAwaitingPayment(
  rows: AdminRegistrationDto[]
): Requests {
  return answer(SIGN_UPS_ADMIN_API, () =>
    HttpResponse.json(createPaginatedAdminRegistrations(rows))
  )
}

/** Renders the real routes, so tabs, links and flag redirects behave as in the app. */
export function renderAdminRoute(
  route: string,
  featureFlags: FeatureFlagsMap = BOTH_ON
): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(
    <Suspense fallback={null}>
      <AppRoutes />
      <RouterProbe />
    </Suspense>,
    { initialRoutes: [route], featureFlags }
  )
}
