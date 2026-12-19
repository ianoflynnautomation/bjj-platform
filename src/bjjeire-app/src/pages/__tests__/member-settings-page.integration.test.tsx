import { http, HttpResponse } from 'msw'
import { screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import type { InsightsOptOutDto } from '@/types/insights'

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

const INSIGHTS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  Attendance: true,
  MemberInsights: true,
}
const copy = uiContent.gym.settings
const OPT_OUT = testApiUrl(API_ROUTES.meInsightsOptOut)

/** Answers the member's choice and records each one saved. */
function seedOptOut(initial: InsightsOptOutDto | number): InsightsOptOutDto[] {
  const saved: InsightsOptOutDto[] = []
  let current = initial
  server.use(
    http.get(OPT_OUT, () =>
      typeof current === 'number'
        ? HttpResponse.json(
            { type: 'urn:bjjeire:not-found', status: current },
            { status: current }
          )
        : HttpResponse.json(current)
    ),
    http.put(OPT_OUT, async ({ request }) => {
      const body = (await request.json()) as InsightsOptOutDto
      saved.push(body)
      current = body
      return HttpResponse.json(body)
    })
  )
  return saved
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
})

// ds-allow-hardcode:start: issue numbers in test titles, not colours
describe('Member settings (#9324)', () => {
  it('#9324 given an adult member, when they opt out of member insights, then their choice is saved and they are told staff see only that from the next run', async () => {
    const saved = seedOptOut({ optOut: false })
    const { user } = renderAdminRoute(paths.memberSettings.path, INSIGHTS_ON)

    const toggle = await screen.findByRole(
      'checkbox',
      { name: copy.optOut },
      LAZY_PAGE
    )
    expect(toggle).not.toBeChecked()
    expect(screen.getByText(copy.optedIn)).toBeInTheDocument()

    await user.click(toggle)

    await waitFor(() => expect(saved).toEqual([{ optOut: true }]))
    expect(await screen.findByText(copy.optedOut)).toBeInTheDocument()
    expect(screen.getByRole('checkbox', { name: copy.optOut })).toBeChecked()

    await user.click(screen.getByRole('checkbox', { name: copy.optOut }))

    await waitFor(() =>
      expect(saved).toEqual([{ optOut: true }, { optOut: false }])
    )
    expect(await screen.findByText(copy.optedIn)).toBeInTheDocument()
  })

  it('#9324 given someone who is not a member, when they open their settings, then they are told there is nothing to set', async () => {
    seedOptOut(404)
    renderAdminRoute(paths.memberSettings.path, INSIGHTS_ON)

    expect(
      await screen.findByText(copy.notMember, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
  })
})
// ds-allow-hardcode:end
