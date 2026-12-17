import { http, HttpResponse } from 'msw'
import { screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { UnavailablePageTestIds } from '@/constants/commonDataTestIds'
import { GymTestIds } from '@/constants/gymDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  createProgress,
  createPromotion,
} from '@/testing/factories/gym.factory'
import type { ProgressDto } from '@/types/belts'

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

const BELTS_ON: FeatureFlagsMap = { ...ALL_OFF, BeltTracking: true }
const copy = uiContent.gym.progress
const { rank } = uiContent.gym
const PROGRESS = testApiUrl(API_ROUTES.meProgress)

function seedProgress(rows: ProgressDto[]): void {
  server.use(http.get(PROGRESS, () => HttpResponse.json(rows)))
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('Member progress (#9233)', () => {
  // ds-allow-hardcode:end
  it('given a member with a rank, when they open their progress, then they see the rank, the history and what is left for the next stripe', async () => {
    seedProgress([
      createProgress({
        history: [
          createPromotion(),
          createPromotion({
            id: 'c40000000000000000000312',
            toStripes: 0,
            on: '2026-01-10',
            source: 'import',
            byName: null,
          }),
        ],
      }),
    ])

    renderAdminRoute(paths.memberProgress.path, BELTS_ON)

    const system = await screen.findByTestId(
      GymTestIds.PROGRESS_SYSTEM,
      {},
      LAZY_PAGE
    )
    expect(within(system).getByText('Adult')).toBeInTheDocument()
    expect(
      within(system).getByRole('heading', { name: rank.step('Blue', 1) })
    ).toBeInTheDocument()
    expect(
      within(system).getByText(copy.next(rank.step('Blue', 2)))
    ).toBeInTheDocument()
    const left = within(system).getByRole('list', { name: copy.leftHeading })
    expect(
      within(left).getByText(rank.check.minClasses(12, 30))
    ).toBeInTheDocument()
    const done = within(system).getByRole('list', { name: copy.metHeading })
    expect(
      within(done).getByText(rank.check.minWeeksAtRank(6, 4))
    ).toBeInTheDocument()
    const history = within(system).getByRole('list', {
      name: copy.historyHeading,
    })
    expect(within(history).getAllByRole('listitem')).toHaveLength(2)
    expect(within(history).getByText(/Colm Coach/)).toBeInTheDocument()
  })

  it('given no requirement on the next step, when the member opens their progress, then the page says none is set', async () => {
    seedProgress([
      createProgress({ requirementsSet: false, met: [], missing: [] }),
    ])

    renderAdminRoute(paths.memberProgress.path, BELTS_ON)

    expect(
      await screen.findByText(copy.noRequirements, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('given a member with no rank, when they open their progress, then the page says so', async () => {
    seedProgress([])

    renderAdminRoute(paths.memberProgress.path, BELTS_ON)

    expect(
      await screen.findByText(copy.empty, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('given the progress cannot be read, when the member opens it, then an error is shown', async () => {
    server.use(
      http.get(PROGRESS, () =>
        HttpResponse.json(
          { type: 'urn:bjjeire:internal-error' },
          { status: 500 }
        )
      )
    )

    renderAdminRoute(paths.memberProgress.path, BELTS_ON)

    expect(
      await screen.findByText(copy.loadFailed, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('given Belt tracking is off, when the member opens their progress, then the page is not there', async () => {
    seedProgress([createProgress()])

    renderAdminRoute(paths.memberProgress.path, ALL_OFF)

    expect(
      await screen.findByTestId(UnavailablePageTestIds.PAGE, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.queryByTestId(GymTestIds.PROGRESS)).not.toBeInTheDocument()
  })
})
