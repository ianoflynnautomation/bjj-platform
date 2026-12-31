import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { applyBranding, resetBranding } from '@/config/branding'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { UnavailablePageTestIds } from '@/constants/commonDataTestIds'
import { GymTestIds } from '@/constants/gymDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import {
  seedBookingOn,
  seedMemberBookings,
} from '@/features/booking/testing/booking-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { createBooking } from '@/testing/factories/booking.factory'
import {
  createClassSession,
  createGymPage,
  createMembership,
  createMembershipPlan,
  createProgress,
} from '@/testing/factories/gym.factory'
import { formatDublinDateTime } from '@/utils/dublin-time'
import type { NotificationKinds } from '@/types/member-app'

const { accountMsal } = vi.hoisted(() => ({
  accountMsal: {
    initialize: vi.fn(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => [{ username: 'aoife' }]),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'account-token' })
    ),
    loginPopup: vi.fn(() => Promise.resolve({})),
    logoutPopup: vi.fn(() => Promise.resolve()),
    clearCache: vi.fn(() => Promise.resolve()),
  },
}))

vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: accountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))

const APP_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  MemberApp: true,
  Gym: true,
  Booking: true,
  BeltTracking: true,
  Attendance: true,
}
const APP_ONLY: FeatureFlagsMap = { ...ALL_OFF, MemberApp: true }
const copy = uiContent.memberApp
const SESSION_AT = '2026-05-31T18:00:00Z'
const NEXT_AT = '2027-01-06T18:00:00Z'
const CODE_LIFE_MS = 30_000
const CHECK_IN = testApiUrl(API_ROUTES.meCheckIn)
const MEMBERSHIPS = testApiUrl(API_ROUTES.meMembership)
const TIMETABLE = testApiUrl(API_ROUTES.timetable)
const PLANS = testApiUrl(API_ROUTES.membershipPlans)
const PROGRESS = testApiUrl(API_ROUTES.meProgress)
const KINDS = testApiUrl(API_ROUTES.meNotificationKinds)
const PUSH = testApiUrl(API_ROUTES.mePush)
const ORGANISATIONS = testApiUrl(API_ROUTES.meOrganisations)

const allOn: NotificationKinds = {
  booking: true,
  waitlist: true,
  payment: true,
  promotion: true,
}

function seedMemberApp(): { authorization: string | null } {
  const seen = { authorization: null as string | null }
  seedBookingOn()
  seedMemberBookings([
    createBooking({ className: 'Fundamentals', startsAt: NEXT_AT }),
  ])
  server.use(
    http.get(CHECK_IN, ({ request }) => {
      seen.authorization = request.headers.get('Authorization')
      return HttpResponse.json({
        code: '482913',
        expiresAt: '2026-12-19T12:00:30Z',
      })
    }),
    http.get(MEMBERSHIPS, () => HttpResponse.json([createMembership()])),
    http.get(TIMETABLE, () =>
      HttpResponse.json([createClassSession({ startsAt: SESSION_AT })])
    ),
    http.get(PLANS, () =>
      HttpResponse.json(createGymPage([createMembershipPlan()]))
    ),
    http.get(PROGRESS, () => HttpResponse.json([createProgress()]))
  )
  return seen
}

/** A new code on every read, each good for one window. */
function seedRotatingCode(): void {
  let reads = 0
  server.use(
    http.get(CHECK_IN, () => {
      reads += 1
      return HttpResponse.json({
        code: `code-${reads}`,
        expiresAt: new Date(Date.now() + CODE_LIFE_MS).toISOString(),
      })
    })
  )
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
  applyBranding({
    organisationName: 'Northside Grappling',
    logoUrl: 'https://cdn.example/logo.png',
    faviconUrl: '',
    contactEmail: 'hello@northside.example',
  })
})

afterEach(() => {
  vi.useRealTimers()
  resetBranding()
})

// ds-allow-hardcode:start: issue numbers in titles, not colours
describe('Members app (#9270)', () => {
  it('#9270 given a signed-in member, when they open the phone app, then they see the organisation, today, the next booking, the check-in code, the timetable, their bookings, membership and progress', async () => {
    const seen = seedMemberApp()
    const { user } = renderAdminRoute(paths.memberHome.path, APP_ON)

    expect(
      await screen.findByRole(
        'heading',
        { name: 'Northside Grappling' },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      screen.getByRole('img', { name: 'Northside Grappling' })
    ).toHaveAttribute('src', 'https://cdn.example/logo.png')
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_TODAY, {}, LAZY_PAGE)
    ).toHaveTextContent(copy.home.today)
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_NEXT)
    ).toHaveTextContent('Fundamentals')
    expect(screen.getByTestId(GymTestIds.MEMBER_APP_NEXT)).toHaveTextContent(
      formatDublinDateTime(NEXT_AT)
    )
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_CHECK_IN)
    ).toHaveTextContent('482913')
    expect(seen.authorization).toBe('Bearer account-token')

    const nav = screen.getByTestId(GymTestIds.MEMBER_APP_NAV)
    await user.click(
      within(nav).getByRole('link', { name: copy.nav.timetable })
    )
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_SESSION, {}, LAZY_PAGE)
    ).toHaveTextContent(formatDublinDateTime(SESSION_AT))

    await user.click(
      within(screen.getByTestId(GymTestIds.MEMBER_APP_NAV)).getByRole('link', {
        name: copy.nav.membership,
      })
    )
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_MEMBERSHIP, {}, LAZY_PAGE)
    ).toHaveTextContent('Monthly')

    await user.click(
      within(screen.getByTestId(GymTestIds.MEMBER_APP_NAV)).getByRole('link', {
        name: copy.nav.bookings,
      })
    )
    expect(
      await screen.findByText('Fundamentals', {}, LAZY_PAGE)
    ).toBeInTheDocument()

    await user.click(
      within(screen.getByTestId(GymTestIds.MEMBER_APP_NAV)).getByRole('link', {
        name: copy.nav.progress,
      })
    )
    expect(await screen.findByText('Adult', {}, LAZY_PAGE)).toBeInTheDocument()
  })
})

describe('Members app (#9273)', () => {
  it('#9273 given features that are off, when the member opens the phone app, then those sections are not there', async () => {
    renderAdminRoute(paths.memberHome.path, APP_ONLY)

    expect(
      await screen.findByRole(
        'heading',
        { name: 'Northside Grappling' },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    const nav = screen.getByTestId(GymTestIds.MEMBER_APP_NAV)
    expect(
      within(nav).queryByRole('link', { name: copy.nav.timetable })
    ).not.toBeInTheDocument()
    expect(
      within(nav).queryByRole('link', { name: copy.nav.bookings })
    ).not.toBeInTheDocument()
    expect(
      within(nav).queryByRole('link', { name: copy.nav.membership })
    ).not.toBeInTheDocument()
    expect(
      within(nav).queryByRole('link', { name: copy.nav.progress })
    ).not.toBeInTheDocument()
    expect(
      within(nav).queryByRole('link', { name: copy.nav.billing })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(GymTestIds.MEMBER_APP_CHECK_IN)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(GymTestIds.MEMBER_APP_NEXT)
    ).not.toBeInTheDocument()
  })

  it('#9270 given the phone home stays open, when the code expires, then the next code is shown', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    seedMemberApp()
    seedRotatingCode()
    renderAdminRoute(paths.memberHome.path, APP_ON, { productionCache: true })
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_CHECK_IN, {}, LAZY_PAGE)
    ).toHaveTextContent('code-1')

    await vi.advanceTimersByTimeAsync(CODE_LIFE_MS)
    expect(await screen.findByText('code-2')).toBeInTheDocument()

    await vi.advanceTimersByTimeAsync(CODE_LIFE_MS)
    expect(await screen.findByText('code-3')).toBeInTheDocument()
  })

  it('#9270 given the phone was locked, when the member looks at the phone home again, then a new code is shown', async () => {
    seedMemberApp()
    seedRotatingCode()
    renderAdminRoute(paths.memberHome.path, APP_ON, { productionCache: true })
    expect(
      await screen.findByTestId(GymTestIds.MEMBER_APP_CHECK_IN, {}, LAZY_PAGE)
    ).toHaveTextContent('code-1')

    window.dispatchEvent(new Event('visibilitychange'))

    expect(await screen.findByText('code-2')).toBeInTheDocument()
  })

  it('#9273 given Booking is off, when the member opens bookings, then the page is not there', async () => {
    renderAdminRoute(paths.memberBookings.path, APP_ONLY)

    expect(
      await screen.findByTestId(UnavailablePageTestIds.PAGE, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })
})
// ds-allow-hardcode:end

describe('Member app notification settings', () => {
  it('given a phone and email switches, when a kind is turned off, then both stores are updated and email is explained', async () => {
    const kindsPuts: NotificationKinds[] = []
    const phonePuts: NotificationKinds[] = []
    server.use(
      http.get(KINDS, () => HttpResponse.json(allOn)),
      http.put(KINDS, async ({ request }) => {
        const body = (await request.json()) as NotificationKinds
        kindsPuts.push(body)
        return HttpResponse.json(body)
      }),
      http.get(PUSH, () =>
        HttpResponse.json([
          {
            id: 'c10000000000000000000099',
            endpoint: 'https://push.example/phone',
            kinds: allOn,
          },
        ])
      ),
      http.put(
        `${PUSH}/c10000000000000000000099/kinds`,
        async ({ request }) => {
          const body = (await request.json()) as NotificationKinds
          phonePuts.push(body)
          return HttpResponse.json({
            id: 'c10000000000000000000099',
            endpoint: 'https://push.example/phone',
            kinds: body,
          })
        }
      ),
      http.get(ORGANISATIONS, () =>
        HttpResponse.json({
          athleteId: 'aoife',
          organisations: [
            {
              id: 'bjjeire',
              name: 'Northside Grappling',
              url: 'https://northside.example',
              logoUrl: '',
              current: true,
            },
            {
              id: 'other-gym',
              name: 'Southside',
              url: 'https://southside.example',
              logoUrl: '',
              current: false,
            },
          ],
        })
      )
    )
    const { user } = renderAdminRoute(paths.memberSettings.path, APP_ONLY)

    expect(
      await screen.findByText(copy.notifications.emailFallback, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.getByText(copy.notifications.emailOnly)).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: copy.organisations.open('Southside') })
    ).toHaveAttribute('href', 'https://southside.example')

    await user.click(
      screen.getByRole('checkbox', { name: copy.notifications.kinds.payment })
    )

    const off = { ...allOn, payment: false }
    await waitFor(() => expect(kindsPuts).toEqual([off]))
    expect(phonePuts).toEqual([off])
  })
})
