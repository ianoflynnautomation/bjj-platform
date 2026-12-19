import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import {
  DASHBOARD_ON,
  renderDashboardPage,
  seedDashboard,
  seedDashboardError,
  seedDashboardFigures,
} from '@/features/insights/testing/insights-test-helpers'
import { seedDashboard as seedSalesDashboard } from '@/features/merch-admin/testing/merch-admin-test-helpers'
import {
  createDashboardDrilldown,
  createDashboardFigure,
  createGymDashboard,
  createMemberRow,
  createSessionRow,
} from '@/testing/factories/insights.factory'
import { createDashboard } from '@/testing/factories/order.factory'
import { signInAsStaff } from '@/testing/staff-session'

const copy = uiContent.insights.dashboard
const { tabs } = uiContent.admin

async function dashboard(): Promise<HTMLElement> {
  return screen.findByTestId(InsightsTestIds.DASHBOARD, {}, LAZY_PAGE)
}

async function figureCards(): Promise<string[]> {
  const cards = await screen.findAllByTestId(
    InsightsTestIds.FIGURE,
    {},
    LAZY_PAGE
  )
  return cards.map(card => card.textContent)
}

// ds-allow-hardcode:start: issue numbers and member names in test titles, not colours
describe('the today screen', () => {
  it("#9280 given an owner, when they open the dashboard, then they see today's classes, members, new members, trials and the last week of check-ins", async () => {
    signInAsStaff('OWNER')
    seedDashboard(createGymDashboard())

    renderDashboardPage()

    await dashboard()
    expect(await figureCards()).toEqual([
      `${copy.figures.sessions}1`,
      `${copy.figures.checkIns}3`,
      `${copy.figures.activeMembers}42`,
      `${copy.figures.newMembers}2`,
      `${copy.figures.newTrials}1`,
    ])
    const sessions = screen.getByTestId(InsightsTestIds.SESSIONS)
    expect(
      within(sessions).getByRole('columnheader', {
        name: copy.sessions.checkIns,
      })
    ).toBeInTheDocument()
    expect(
      within(sessions).queryByRole('columnheader', {
        name: copy.sessions.booked,
      })
    ).not.toBeInTheDocument()
    const row = within(sessions).getByTestId(InsightsTestIds.SESSION_ROW)
    expect(within(row).getByText('Fundamentals')).toBeInTheDocument()
    expect(within(row).getByText('20')).toBeInTheDocument()
    const trend = screen.getByTestId(InsightsTestIds.TREND)
    const table = within(trend).getByRole('table', {
      name: copy.trend.tableCaption,
    })
    expect(within(table).getAllByRole('row')).toHaveLength(8)
  })

  it('#9280 given Billing is on and the caller may see money, when the dashboard loads, then revenue shows this month against last month and failed payments', async () => {
    signInAsStaff('OWNER')
    seedDashboard(
      createGymDashboard({
        figures: [
          createDashboardFigure('activeMembers', 42),
          createDashboardFigure('revenue', 700000, {
            currency: 'EUR',
            previous: 300000,
          }),
          createDashboardFigure('failedPayments', 1),
        ],
      })
    )

    renderDashboardPage({ ...DASHBOARD_ON, Billing: true })

    const revenue = (
      await screen.findAllByTestId(InsightsTestIds.FIGURE, {}, LAZY_PAGE)
    )[1]
    expect(revenue).toHaveTextContent(copy.figures.revenue)
    expect(revenue).toHaveTextContent('€7,000.00')
    expect(revenue).toHaveTextContent('Last month: €3,000.00')
  })

  it('#9280 given Member insights is on, when a coach opens the dashboard, then members drifting shows and leads to the members behind it', async () => {
    signInAsStaff('COACH')
    seedDashboard(
      createGymDashboard({
        figures: [createDashboardFigure('membersDrifting', 3)],
      })
    )
    seedDashboardFigures({
      membersDrifting: createDashboardDrilldown('membersDrifting', [
        createMemberRow({ label: 'Aoife Byrne' }),
      ]),
    })
    const { user } = renderDashboardPage({
      ...DASHBOARD_ON,
      MemberInsights: true,
    })

    const figure = (
      await screen.findAllByTestId(InsightsTestIds.FIGURE, {}, LAZY_PAGE)
    )[0]
    expect(figure).toHaveTextContent(copy.figures.membersDrifting)
    expect(figure).toHaveTextContent('3')
    await user.click(
      screen.getByRole('button', {
        name: `Show the records behind ${copy.figures.membersDrifting}`,
      })
    )
    const list = await screen.findByTestId(InsightsTestIds.DRILLDOWN)
    expect(await within(list).findByText('Aoife Byrne')).toBeInTheDocument()
  })

  it('#9281 given a figure, when the owner selects it, then the members behind it are listed and their count is the figure', async () => {
    signInAsStaff('OWNER')
    seedDashboard(createGymDashboard())
    const members = [
      createMemberRow(),
      createMemberRow({ id: 'd50000000000000000000202', label: 'Brian Kelly' }),
    ]
    seedDashboardFigures({
      newMembers: createDashboardDrilldown('newMembers', members),
    })
    const { user } = renderDashboardPage()

    await user.click(
      await screen.findByRole(
        'button',
        { name: `Show the records behind ${copy.figures.newMembers}` },
        LAZY_PAGE
      )
    )

    const list = await screen.findByTestId(InsightsTestIds.DRILLDOWN)
    expect(
      await within(list).findByText('2 records', {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      within(list)
        .getAllByTestId(InsightsTestIds.DRILLDOWN_ROW)
        .map(row => row.firstChild?.textContent)
    ).toEqual(['Aoife Byrne', 'Brian Kelly'])
    expect(
      screen.getByRole('button', {
        name: `Show the records behind ${copy.figures.newMembers}`,
      })
    ).toHaveAttribute('aria-pressed', 'true')

    await user.click(
      within(list).getByRole('button', { name: copy.drilldown.close })
    )
    expect(
      screen.queryByTestId(InsightsTestIds.DRILLDOWN)
    ).not.toBeInTheDocument()
  })

  it('#9281 given revenue in a currency, when the owner selects it, then that currency is asked for and the total is shown', async () => {
    signInAsStaff('OWNER')
    seedDashboard(
      createGymDashboard({
        figures: [
          createDashboardFigure('revenue', 7000, {
            currency: 'EUR',
            previous: 3000,
          }),
        ],
      })
    )
    const asked = seedDashboardFigures({
      revenue: createDashboardDrilldown(
        'revenue',
        [createMemberRow({ amount: 7000, currency: 'EUR' })],
        { total: 7000, currency: 'EUR' }
      ),
    })
    const { user } = renderDashboardPage({ ...DASHBOARD_ON, Billing: true })

    await dashboard()
    await user.click(
      await screen.findByRole('button', {
        name: `Show the records behind ${copy.figures.revenue}`,
      })
    )

    const list = await screen.findByTestId(InsightsTestIds.DRILLDOWN)
    expect(
      await within(list).findByText(/Total: €70\.00/u, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(asked[0]?.get('currency')).toBe('EUR')
  })

  it('#9282 given front desk staff, when they sign in, then the Dashboard tab is theirs too', async () => {
    signInAsStaff('FRONT_DESK')
    seedDashboard(createGymDashboard())

    renderDashboardPage()

    await dashboard()
    const nav = screen.getByRole('navigation', { name: tabs.label })
    expect(
      within(nav).getByRole('link', { name: tabs.dashboard })
    ).toHaveAttribute('href', paths.adminDashboard.getHref())
  })

  it('#9283 given Attendance is off, when the dashboard loads, then check-ins are left out without an error', async () => {
    signInAsStaff('OWNER')
    seedDashboard({
      day: '2026-05-31',
      locationIds: ['bbbbbbbbbbbbbbbbbbbbbbbb'],
      figures: [
        createDashboardFigure('sessions', 1),
        createDashboardFigure('activeMembers', 42),
      ],
      sessions: [createSessionRow({ checkIns: undefined, booked: 3 })],
    })

    renderDashboardPage({ ...DASHBOARD_ON, Attendance: false, Booking: true })

    expect(await figureCards()).toEqual([
      `${copy.figures.sessions}1`,
      `${copy.figures.activeMembers}42`,
    ])
    const sessions = screen.getByTestId(InsightsTestIds.SESSIONS)
    expect(
      within(sessions).queryByRole('columnheader', {
        name: copy.sessions.checkIns,
      })
    ).not.toBeInTheDocument()
    expect(
      within(sessions).getByRole('columnheader', {
        name: copy.sessions.booked,
      })
    ).toBeInTheDocument()
    expect(screen.queryByTestId(InsightsTestIds.TREND)).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('#9283 given every feature behind the figures is off, when the dashboard loads, then it says how to switch them on', async () => {
    signInAsStaff('OWNER')
    seedDashboard({ day: '2026-05-31', locationIds: [], figures: [] })

    renderDashboardPage({ ...ALL_OFF, Dashboard: true })

    expect(
      await screen.findByTestId(InsightsTestIds.NOTHING_ON, {}, LAZY_PAGE)
    ).toHaveTextContent(copy.nothingOn)
    expect(screen.queryByTestId(InsightsTestIds.FIGURE)).not.toBeInTheDocument()
  })

  it('given the dashboard cannot be read, when it loads, then an error offers a retry', async () => {
    signInAsStaff('OWNER')
    seedDashboardError()

    renderDashboardPage()

    expect(
      await screen.findByText(copy.loadFailed, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })
})

describe('the merch sales dashboard moves to /admin/shop/dashboard', () => {
  it('given Dashboard is off and merch is on, when the organiser opens /admin/dashboard, then they land on the sales dashboard', async () => {
    signInAsStaff('OWNER')
    seedSalesDashboard(() => createDashboard())

    renderAdminRoute(paths.adminDashboard.path, { ...ALL_OFF, Merch: true })

    await waitFor(
      () =>
        expect(screen.getByTestId('router-probe-pathname')).toHaveTextContent(
          paths.adminShopDashboard.path
        ),
      LAZY_PAGE
    )
    expect(
      await screen.findByRole(
        'heading',
        { name: uiContent.merchAdmin.dashboard.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    const nav = screen.getByRole('navigation', { name: tabs.label })
    expect(within(nav).getByTestId(AdminTestIds.TAB_SALES)).toHaveAttribute(
      'href',
      paths.adminShopDashboard.getHref()
    )
  })

  it('given Dashboard and merch are both on, when the organiser opens /admin/dashboard, then the today screen stays and Sales is its own tab', async () => {
    signInAsStaff('OWNER')
    seedDashboard(createGymDashboard())

    renderDashboardPage({ ...DASHBOARD_ON, Merch: true })

    await dashboard()
    expect(screen.getByTestId('router-probe-pathname')).toHaveTextContent(
      paths.adminDashboard.path
    )
    const nav = screen.getByRole('navigation', { name: tabs.label })
    expect(within(nav).getByRole('link', { name: tabs.sales })).toHaveAttribute(
      'href',
      paths.adminShopDashboard.getHref()
    )
  })
})
// ds-allow-hardcode:end
