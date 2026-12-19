import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { LAZY_PAGE } from '@/features/admin/testing/admin-test-helpers'
import {
  ANALYTICS_ON,
  renderAnalyticsPage,
  seedClassFill,
  seedPeakHours,
} from '@/features/insights/testing/insights-test-helpers'
import {
  createClassFill,
  createClassFillReport,
  createPeakHours,
} from '@/testing/factories/insights.factory'
import { signInAsStaff } from '@/testing/staff-session'

const copy = uiContent.insights.analytics
const { tabs } = uiContent.admin

// ds-allow-hardcode:start: issue numbers and class names in test titles, not colours
describe('attendance patterns', () => {
  it('#9300 given check-ins, when an owner opens attendance patterns, then the busiest weekday and hour is named and each cell holds its count', async () => {
    signInAsStaff('OWNER')
    seedPeakHours(createPeakHours())
    seedClassFill(createClassFillReport([]))

    renderAnalyticsPage()

    const busiest = await screen.findByTestId(
      InsightsTestIds.PEAK_BUSIEST,
      {},
      LAZY_PAGE
    )
    expect(busiest).toHaveTextContent(
      'Busiest: Tuesday at 18:00, 12 check-ins.'
    )
    const heatmap = screen.getByRole('table', {
      name: 'Check-ins by weekday and hour at Dublin',
    })
    expect(
      within(heatmap).getByTitle('Tuesday 18:00: 12 check-ins')
    ).toHaveTextContent('12')
    expect(
      within(heatmap).getByTitle('Monday 18:00: 0 check-ins')
    ).toHaveTextContent('')
    const months = screen.getByRole('table', { name: copy.peak.months })
    expect(within(months).getByText('May 2026')).toBeInTheDocument()
    expect(within(months).getByText('25')).toBeInTheDocument()
  })

  it('#9300 given no check-ins, when the page loads, then it says so instead of naming a busiest hour', async () => {
    signInAsStaff('MANAGER')
    seedPeakHours(
      createPeakHours({ cells: [], months: [], busiest: undefined })
    )
    seedClassFill(createClassFillReport([]))

    renderAnalyticsPage()

    expect(
      await screen.findByTestId(InsightsTestIds.PEAK_BUSIEST, {}, LAZY_PAGE)
    ).toHaveTextContent(copy.peak.noCheckIns)
    expect(await screen.findByText(copy.classes.empty)).toBeInTheDocument()
  })

  it('#9301 given classes, when the page loads, then each shows its average fill, its weeks and whether it fills or runs under', async () => {
    signInAsStaff('OWNER')
    seedPeakHours(createPeakHours())
    seedClassFill(
      createClassFillReport([
        createClassFill(),
        createClassFill({
          classId: 'd50000000000000000000702',
          name: 'Open mat',
          basis: 'usualSize',
          averageFill: 20,
          status: 'under',
          trend: [{ weekStart: '2026-05-04', fill: 20 }],
        }),
        createClassFill({
          classId: 'd50000000000000000000703',
          name: 'Kids',
          basis: undefined,
          averageFill: undefined,
          status: undefined,
          trend: [],
        }),
      ])
    )

    renderAnalyticsPage()

    const rows = await screen.findAllByTestId(
      InsightsTestIds.CLASS_FILL_ROW,
      {},
      LAZY_PAGE
    )
    expect(rows).toHaveLength(3)
    expect(rows[0]).toHaveTextContent('Fundamentals')
    expect(rows[0]).toHaveTextContent('85%')
    expect(rows[0]).toHaveTextContent('80% → 90%')
    expect(rows[0]).toHaveTextContent(copy.classes.statuses.fills)
    expect(rows[1]).toHaveTextContent(copy.classes.usualSize)
    expect(rows[1]).toHaveTextContent(copy.classes.statuses.under)
    expect(rows[2]).toHaveTextContent(copy.classes.noBasis)
  })

  it('#9301 given the levels, when the owner changes them, then the classes are asked for against the new levels', async () => {
    signInAsStaff('OWNER')
    seedPeakHours(createPeakHours())
    const asked = seedClassFill(createClassFillReport([createClassFill()]))
    const { user } = renderAnalyticsPage()
    await screen.findAllByTestId(InsightsTestIds.CLASS_FILL_ROW, {}, LAZY_PAGE)
    expect(asked[0]?.get('below')).toBe('25')
    expect(asked[0]?.get('fills')).toBe('80')

    const fills = screen.getByLabelText(copy.classes.fills)
    await user.clear(fills)
    await user.type(fills, '90')

    await waitFor(() => expect(asked.at(-1)?.get('fills')).toBe('90'))
  })

  it('#9301 given levels the wrong way round, when the owner enters them, then the mistake is explained', async () => {
    signInAsStaff('OWNER')
    seedPeakHours(createPeakHours())
    seedClassFill(createClassFillReport([createClassFill()]))
    const { user } = renderAnalyticsPage()
    await screen.findAllByTestId(InsightsTestIds.CLASS_FILL_ROW, {}, LAZY_PAGE)

    const below = screen.getByLabelText(copy.classes.below)
    await user.clear(below)
    await user.type(below, '95')

    expect(
      await screen.findByText(copy.classes.levelsInvalid)
    ).toBeInTheDocument()
  })

  it('#9300 given Attendance is off at the locations, when the page loads, then it says so without an error', async () => {
    signInAsStaff('OWNER')
    seedPeakHours(404)
    seedClassFill(404)

    renderAnalyticsPage()

    expect(
      await screen.findByText(copy.notOn, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('#9300 given a front desk login, when they open attendance patterns, then the page is not allowed and there is no tab', async () => {
    signInAsStaff('FRONT_DESK')

    renderAnalyticsPage(ANALYTICS_ON)

    expect(
      await screen.findByRole(
        'heading',
        { name: uiContent.staff.notAllowed.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.attendanceAnalytics })
    ).not.toBeInTheDocument()
  })
})
// ds-allow-hardcode:end
