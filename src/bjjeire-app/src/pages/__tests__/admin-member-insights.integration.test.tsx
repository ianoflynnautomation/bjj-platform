import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { LAZY_PAGE } from '@/features/admin/testing/admin-test-helpers'
import {
  renderMemberInsightsPage,
  seedMemberInsights,
  trackLocationRequests,
} from '@/features/insights/testing/insights-test-helpers'
import {
  createMemberHealth,
  createMemberInsights,
  createMemberInsightsLookBack,
} from '@/testing/factories/insights.factory'
import { signInAsStaff } from '@/testing/staff-session'

const copy = uiContent.insights.memberInsights
const { tabs } = uiContent.admin

async function rows(): Promise<HTMLElement[]> {
  return screen.findAllByTestId(
    InsightsTestIds.MEMBER_HEALTH_ROW,
    {},
    LAZY_PAGE
  )
}

// ds-allow-hardcode:start: issue numbers and figures in test titles and assertions, not colours
describe('member insights', () => {
  it('#9320 given Member insights is on, when a coach opens it, then they see drifting members first with the reasons, and can choose another label', async () => {
    signInAsStaff('COACH')
    seedMemberInsights(createMemberInsights())
    const { user } = renderMemberInsightsPage()

    const drifting = await rows()
    expect(drifting).toHaveLength(1)
    expect(drifting[0]).toHaveTextContent('Aoife Byrne')
    expect(drifting[0]).toHaveTextContent('Drifting')
    expect(drifting[0]).toHaveTextContent(
      'Attending 0 a week, down from a usual 2'
    )
    expect(screen.getByText('Worked out on 31 May 2026.')).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: tabs.memberInsights })
    ).toBeVisible()

    await user.click(screen.getByRole('button', { name: 'Thriving (1)' }))

    const thriving = await rows()
    expect(thriving).toHaveLength(1)
    expect(thriving[0]).toHaveTextContent('Brian Daly')
    expect(thriving[0]).toHaveTextContent('Ready for their next stripe or belt')
    expect(thriving[0]).toHaveTextContent('Trained every week for 8 weeks')
  })

  it('#9324 given a member who opted out, when staff list everyone, then they see only that the member opted out', async () => {
    signInAsStaff('OWNER')
    seedMemberInsights(createMemberInsights())
    const { user } = renderMemberInsightsPage()
    await rows()

    await user.click(screen.getByRole('button', { name: 'Opted out (1)' }))

    const optedOut = await rows()
    expect(optedOut).toHaveLength(1)
    expect(optedOut[0]).toHaveTextContent('Ciaran Moore')
    expect(optedOut[0]).toHaveTextContent(copy.labels.optedOut)
    expect(optedOut[0]).not.toHaveTextContent('Attending')
    expect(
      within(optedOut[0]).queryByRole('button', { name: /Show/u })
    ).not.toBeInTheDocument()
  })

  it('#9321 given a drifting member, when the coach opens them, then they see the reasons, the history and a drafted message that only they can send', async () => {
    signInAsStaff('COACH')
    seedMemberInsights(createMemberInsights(), {
      c10000000000000000000001: createMemberHealth(),
    })
    const { user } = renderMemberInsightsPage()
    await rows()

    await user.click(screen.getByRole('button', { name: 'Show Aoife Byrne' }))

    const detail = await screen.findByTestId(InsightsTestIds.MEMBER_HEALTH)
    expect(
      within(detail).getByRole('heading', { name: 'Aoife Byrne' })
    ).toBeVisible()
    expect(detail).toHaveTextContent('2 missed bookings in the last 4 weeks')
    expect(detail).toHaveTextContent('Steady from 2 March 2026')
    expect(detail).toHaveTextContent('Drifting from 20 May 2026')
    const draft = within(detail).getByLabelText(copy.detail.draftLabel)
    expect(draft).toHaveValue(
      "Hi Aoife,\n\nWe've missed you on the mats lately."
    )
    expect(detail).toHaveTextContent(copy.detail.draftNote)
    expect(
      within(detail).getByRole('button', { name: copy.detail.copy })
    ).toBeVisible()
  })

  it('#9323 given members labelled drifting 90 to 180 days ago, when an owner opens member insights, then they see how many cancelled', async () => {
    signInAsStaff('OWNER')
    seedMemberInsights(
      createMemberInsights(),
      {},
      createMemberInsightsLookBack()
    )
    renderMemberInsightsPage()

    const lookBack = await screen.findByTestId(
      InsightsTestIds.MEMBER_INSIGHTS_LOOK_BACK,
      {},
      LAZY_PAGE
    )
    expect(lookBack).toHaveTextContent(
      'Of 12 members labelled drifting between 2 December 2025 and 2 March 2026, 5 cancelled within 90 days.'
    )
  })

  it('#9323 given a member who left and came back, when the coach opens them, then the history shows when they were not labelled', async () => {
    signInAsStaff('COACH')
    seedMemberInsights(createMemberInsights(), {
      c10000000000000000000001: createMemberHealth({
        history: [
          { on: '2026-01-05', label: 'drifting' },
          { on: '2026-02-01', label: 'unlabelled' },
          { on: '2026-05-20', label: 'drifting' },
        ],
      }),
    })
    const { user } = renderMemberInsightsPage()
    await rows()

    await user.click(screen.getByRole('button', { name: 'Show Aoife Byrne' }))

    const detail = await screen.findByTestId(InsightsTestIds.MEMBER_HEALTH)
    expect(detail).toHaveTextContent('Not labelled from 1 February 2026')
    expect(detail).toHaveTextContent('Drifting from 20 May 2026')
  })

  it('#9320 given a coach, when they open member insights, then the locations list they may not read is never requested', async () => {
    signInAsStaff('COACH')
    seedMemberInsights(createMemberInsights())
    const locationRequests = trackLocationRequests()
    renderMemberInsightsPage()
    await rows()

    expect(locationRequests).toHaveLength(0)
    expect(
      screen.getByRole('option', { name: copy.allLocations })
    ).toBeInTheDocument()
  })

  it('#9320 given the front desk, when they open member insights, then the tab is absent and the page is not allowed', async () => {
    signInAsStaff('FRONT_DESK')
    seedMemberInsights(createMemberInsights())
    renderMemberInsightsPage()

    expect(
      await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
    ).toBeVisible()
    expect(
      screen.queryByRole('link', { name: tabs.memberInsights })
    ).not.toBeInTheDocument()
  })
})
// ds-allow-hardcode:end
