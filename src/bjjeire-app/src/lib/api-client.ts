import Axios from 'axios'
import type { AxiosInstance, AxiosError, AxiosRequestConfig } from 'axios'
import { env } from '@/config/env'
import { API_BASE_PATH, API_RESOURCE_ROUTES } from '@/config/api-routes'
import { logger } from '@/lib/logger'

/**
 * Reads are public and carry no token, except the organiser's reads, which
 * list drafts, stock or private details and answer 401 without one:
 * `/competition/admin…`, `/competition/{id}/registration`,
 * the shop's `/product/admin…` and `/order/admin…` (ADR-0016), the
 * account tools' `/account/admin…` (#7030), `/organisation/admin…`, and the
 * staff routes `/staff/me…` and `/staff/admin…` (spec 007 slice 5), the
 * owner's feature switches `/feature/admin…` (spec 010), and the gym admin
 * reads `/member/admin…`, `/membership-plan/admin…`, `/membership/admin…`
 * and `/timetable/admin…` (spec 010 slice S2), plus `/attendance/admin…`
 * and `/access/admin…` (spec 010 slice S3), `/belt/admin…` (slice S4),
 * `/dashboard/admin…` (slice S5), `/billing/admin…` (slice S6), `/booking/admin…` (slice S7), `/pos/admin…` (slice S9),
 * `/report/admin…` and `/attendance-analytics/admin…` (slice S10), `/forecast/admin…` (slice S11), and
 * `/member-insights/admin…` (slice S12).
 */
function isAdminRead(url: string | undefined): boolean {
  const route = routeOf(url)
  const {
    competitions,
    competitionsAdmin,
    productsAdmin,
    ordersAdmin,
    organisationAdmin,
    staffMe,
    staffAdmin,
    featureAdmin,
    memberAdmin,
    membershipPlanAdmin,
    membershipAdmin,
    timetableAdmin,
    attendanceAdmin,
    accessAdmin,
    beltAdmin,
    dashboardAdmin,
    billingAdmin,
    bookingAdmin,
    posAdmin,
    reportAdmin,
    attendanceAnalyticsAdmin,
    forecastAdmin,
    memberInsightsAdmin,
  } = API_RESOURCE_ROUTES
  return (
    isAccountAdminRoute(route) ||
    [
      competitionsAdmin,
      productsAdmin,
      ordersAdmin,
      organisationAdmin,
      staffMe,
      staffAdmin,
      featureAdmin,
      memberAdmin,
      membershipPlanAdmin,
      membershipAdmin,
      timetableAdmin,
      attendanceAdmin,
      accessAdmin,
      beltAdmin,
      dashboardAdmin,
      billingAdmin,
      bookingAdmin,
      posAdmin,
      reportAdmin,
      attendanceAnalyticsAdmin,
      forecastAdmin,
      memberInsightsAdmin,
    ].some(admin => route === admin || route.startsWith(`${admin}/`)) ||
    (route.startsWith(`${competitions}/`) &&
      /^\/[^/]+\/registration(?:\/|$)/u.test(route.slice(competitions.length)))
  )
}

/**
 * The organiser's account tools (#7030 to #7032). They sit under `/account` but
 * take the organiser token, never the account holder's.
 */
function isAccountAdminRoute(route: string): boolean {
  const { accountAdmin } = API_RESOURCE_ROUTES
  return route === accountAdmin || route.startsWith(`${accountAdmin}/`)
}

/**
 * Routes that act for the signed-in account holder and carry the account
 * token, whatever the method (ADR-0012, ADR-0019). The organiser token is
 * never sent on them. The account token is sent nowhere else, except on a
 * checkout made while signed in.
 */
function routeOf(url: string | undefined): string {
  return `/${(url ?? '').replace(/^\/+/u, '')}`.split('?')[0]
}

/** The paired tablet. Pairing itself uses the staff token. */
function isKioskDeviceRoute(url: string | undefined): boolean {
  const path = routeOf(url)
  const kiosk = API_RESOURCE_ROUTES.attendanceKiosk
  return (
    path !== `${kiosk}/pair` && (path === kiosk || path.startsWith(`${kiosk}/`))
  )
}

function isAccountRoute(url: string | undefined): boolean {
  const path = routeOf(url)
  const {
    account,
    registration,
    competitions,
    meMembership,
    meFamily,
    meProgress,
    meBilling,
    meBooking,
    meInsightsOptOut,
    meCheckIn,
    mePush,
    meOrganisations,
    meNotificationKinds,
  } = API_RESOURCE_ROUTES
  if (isAccountAdminRoute(path)) {
    return false
  }
  return (
    [
      account,
      registration,
      meMembership,
      meFamily,
      meProgress,
      meBilling,
      meBooking,
      meInsightsOptOut,
      meCheckIn,
      mePush,
      meOrganisations,
      meNotificationKinds,
    ].some(prefix => path === prefix || path.startsWith(`${prefix}/`)) ||
    (path.startsWith(`${competitions}/`) && path.endsWith('/eligible-division'))
  )
}

/**
 * Starting a checkout (ADR-0016, #6012). A guest sends no token; a signed-in
 * account holder sends theirs, so the order belongs to the account (#7007).
 * It never loads the organiser sign-in.
 */
function isCheckoutWrite(url: string | undefined): boolean {
  const path = routeOf(url)
  // Joining a gym online works the same way: a guest, or the signed-in athlete (spec 010 #9211).
  return (
    path === API_RESOURCE_ROUTES.orders || path === API_RESOURCE_ROUTES.join
  )
}

/** A visitor's trial class (spec 010 #9244): a public write that sends no token. */
function isPublicWrite(url: string | undefined): boolean {
  return routeOf(url) === API_RESOURCE_ROUTES.trial
}

/**
 * The account token for a checkout, or null for a guest. A session that can no
 * longer give a token checks out as a guest with the email shown, and the
 * order then links by that email (spec edge case "sign-in expires during
 * checkout").
 */
async function optionalAccountToken(): Promise<string | null> {
  try {
    const { hasAccountSession, getAccountToken } =
      await import('@/lib/account-auth')
    return (await hasAccountSession()) ? await getAccountToken() : null
  } catch (error) {
    logger.warn('Checkout continues as a guest: no account token', {
      message: error instanceof Error ? error.message : String(error),
    })
    return null
  }
}

class ApiService {
  private readonly instance: AxiosInstance

  constructor() {
    this.instance = Axios.create({
      baseURL: `${env.API_URL}${API_BASE_PATH}`,
      headers: { 'Content-Type': 'application/json' },
    })
    this.setupRequestInterceptor()
    this.setupErrorLoggingInterceptor()
  }

  private setupRequestInterceptor(): void {
    this.instance.interceptors.request.use(async config => {
      // The client is built before /config.json is applied, so the origin is read per request.
      config.baseURL = `${env.API_URL}${API_BASE_PATH}`
      const method = (config.method ?? 'get').toLowerCase()

      if (isKioskDeviceRoute(config.url)) {
        const { getKioskToken } = await import('@/lib/kiosk-device')
        const token = await getKioskToken()
        if (token === null) {
          logger.error('No paired tablet; blocking the check-in request:', {
            url: config.url,
          })
          throw new Error('No paired tablet')
        }
        config.headers.set('Authorization', `Bearer ${token}`)
        return config
      }
      if (isAccountRoute(config.url)) {
        const { getAccountToken } = await import('@/lib/account-auth')
        const token = await getAccountToken()
        if (token !== null) {
          config.headers.set('Authorization', `Bearer ${token}`)
        }
        return config
      }
      if (method === 'post' && isCheckoutWrite(config.url)) {
        const token = await optionalAccountToken()
        if (token !== null) {
          config.headers.set('Authorization', `Bearer ${token}`)
        }
        return config
      }
      if (method === 'get' && !isAdminRead(config.url)) {
        return config
      }
      if (method === 'post' && isPublicWrite(config.url)) {
        return config
      }
      // Public reads never need a token, so the sign-in code loads only for a write or an admin read.
      const { getAdminToken } = await import('@/lib/staff-auth')
      let token: string | null
      try {
        token = await getAdminToken()
      } catch (error) {
        logger.error(
          'Silent token acquisition failed; blocking unauthenticated write:',
          { url: config.url }
        )
        throw error
      }
      if (token !== null) {
        config.headers.set('Authorization', `Bearer ${token}`)
      }
      return config
    })
  }

  private setupErrorLoggingInterceptor(): void {
    this.instance.interceptors.response.use(undefined, (error: AxiosError) => {
      if (error.response !== undefined) {
        logger.error('API error:', {
          status: error.response.status,
          url: error.config?.url,
          message: error.message,
        })
      } else if (error.request === undefined) {
        logger.error('Error setting up request:', error.message)
      } else {
        logger.error('No response received:', {
          url: error.config?.url,
          message: error.message,
        })
      }
      return Promise.reject(error)
    })
  }

  async get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const response = await this.instance.get<T>(url, config)
    return response.data
  }

  async post<T>(
    url: string,
    data?: unknown,
    config?: AxiosRequestConfig
  ): Promise<T> {
    const response = await this.instance.post<T>(url, data, config)
    return response.data
  }

  async put<T>(
    url: string,
    data?: unknown,
    config?: AxiosRequestConfig
  ): Promise<T> {
    const response = await this.instance.put<T>(url, data, config)
    return response.data
  }

  async delete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const response = await this.instance.delete<T>(url, config)
    return response.data
  }
}

export const api = new ApiService()
