import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { LAZY_PAGE } from '@/features/admin/testing/admin-test-helpers'
import {
  REPORTS_ON,
  renderReportsPage,
  seedReportDrilldown,
  seedReportExport,
  seedReportSchedules,
  seedReports,
} from '@/features/insights/testing/insights-test-helpers'
import { seedStaffLogins } from '@/features/staff/testing/staff-test-helpers'
import {
  createReport,
  createReportDrilldown,
  createReportRecord,
  createReportRow,
  createReportSchedule,
} from '@/testing/factories/insights.factory'
import {
  createLocation,
  createPaginatedLocations,
} from '@/testing/factories/location.factory'
import { createStaffLogin } from '@/testing/factories/staff.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { signInAsStaff } from '@/testing/staff-session'

const copy = uiContent.insights.reports
const { tabs } = uiContent.admin

async function table(): Promise<HTMLElement> {
  return screen.findByTestId(InsightsTestIds.REPORT_TABLE, {}, LAZY_PAGE)
}

function rowTexts(container: HTMLElement): string[] {
  return within(container)
    .getAllByTestId(InsightsTestIds.REPORT_ROW)
    .map(row =>
      Array.from(row.children)
        .slice(0, 3)
        .map(cell => cell.textContent)
        .join(' | ')
    )
}

// ds-allow-hardcode:start: issue numbers, plan and member names in test titles, not colours
describe('reports', () => {
  it('#9290 given an owner, when they open reports, then revenue is shown in total and by plan for the period', async () => {
    signInAsStaff('OWNER')
    const asked = seedReports({ revenue: createReport() })

    renderReportsPage()

    const report = await table()
    expect(rowTexts(report)).toEqual([
      `${copy.metrics.revenue} | ${copy.total} (EUR) | €120.00`,
      `${copy.metrics.revenue} | Adults monthly | €90.00`,
      `${copy.metrics.revenue} | ${copy.noPlan} | €30.00`,
    ])
    expect(asked[0]?.get('dimension')).toBe('location')
    expect(asked[0]?.get('from')).toMatch(/^\d{4}-\d{2}-01$/u)
  })

  it('#9290 given revenue, when the owner splits it by payment method, then that dimension is asked for', async () => {
    signInAsStaff('OWNER')
    const asked = seedReports({ revenue: createReport() })
    const { user } = renderReportsPage()
    await table()

    await user.selectOptions(
      screen.getByLabelText(copy.dimensionLabel),
      copy.dimensions.method
    )

    await waitFor(() => expect(asked.at(-1)?.get('dimension')).toBe('method'))
  })

  it('#9290 given retention, when the owner opens it, then the churn rate shows as a percentage of the memberships at the start', async () => {
    signInAsStaff('OWNER')
    seedReports({
      revenue: createReport(),
      retention: createReport({
        report: 'retention',
        dimension: undefined,
        rows: [
          createReportRow('joins', 4),
          createReportRow('churnRate', 1250, { count: 1, base: 8 }),
          createReportRow('averageMembershipDays', 92, { count: 6 }),
        ],
      }),
    })
    const { user } = renderReportsPage()
    await table()

    await user.click(screen.getByRole('button', { name: copy.kinds.retention }))

    await waitFor(() => expect(screen.getByText('12.5%')).toBeInTheDocument())
    expect(screen.getByText('1 of 8 memberships')).toBeInTheDocument()
    expect(screen.getByText('92 days')).toBeInTheDocument()
  })

  it('#9290 given a report row, when the owner selects its records, then the records behind it are listed and their count is the row count', async () => {
    signInAsStaff('OWNER')
    seedReports({ revenue: createReport() })
    const asked = seedReportDrilldown(
      createReportDrilldown(
        'revenue',
        [
          createReportRecord(),
          createReportRecord({
            id: 'd50000000000000000000402',
            label: 'Brian Kelly',
          }),
        ],
        { total: 9000, currency: 'EUR' }
      )
    )
    const { user } = renderReportsPage()
    await table()

    await user.click(
      screen.getByRole('button', {
        name: `Show the records behind ${copy.metrics.revenue}, Adults monthly`,
      })
    )

    const list = await screen.findByTestId(InsightsTestIds.REPORT_DRILLDOWN)
    expect(
      await within(list).findByText(/2 records/u, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(within(list).getByText(/Total: €90\.00/u)).toBeInTheDocument()
    expect(
      within(list).getAllByTestId(InsightsTestIds.REPORT_DRILLDOWN_ROW)
    ).toHaveLength(2)
    expect(asked[0]?.get('metric')).toBe('revenue')
    expect(asked[0]?.get('dimension')).toBe('plan')
    expect(asked[0]?.get('key')).toBe('d50000000000000000000301')
    expect(asked[0]?.get('currency')).toBe('EUR')
  })

  it('#9291 given a report, when the owner exports it, then the spreadsheet for the same period is fetched and saved as a file', async () => {
    signInAsStaff('OWNER')
    const reports = seedReports({ revenue: createReport() })
    const exported = seedReportExport('metric,dimension\r\nrevenue,\r\n')
    const createObjectURL = vi.fn(() => 'blob:report')
    Object.assign(URL, { createObjectURL, revokeObjectURL: vi.fn() })
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => {})
    const { user } = renderReportsPage()
    await table()

    await user.click(screen.getByRole('button', { name: copy.export }))

    await waitFor(() => expect(click).toHaveBeenCalled())
    expect(createObjectURL).toHaveBeenCalled()
    expect(exported[0]?.get('from')).toBe(reports[0]?.get('from'))
    expect(exported[0]?.get('to')).toBe(reports[0]?.get('to'))
    expect(exported[0]?.get('dimension')).toBe('location')
  })

  it('#9291 given an owner, when they schedule the report to a manager every Monday, then the schedule is saved with those recipients', async () => {
    const session = signInAsStaff('OWNER')
    seedReports({ revenue: createReport() })
    const manager = createStaffLogin({
      id: '5af000000000000000000002',
      displayName: 'Maire Manager',
      role: 'MANAGER',
    })
    seedStaffLogins([manager])
    const schedules = seedReportSchedules([])
    const { user } = renderReportsPage()
    await table()

    const form = await screen.findByTestId(InsightsTestIds.SCHEDULE_FORM)
    await user.type(
      within(form).getByLabelText(copy.schedules.name),
      'Weekly revenue'
    )
    await user.click(
      await within(form).findByRole('checkbox', { name: 'Maire Manager' })
    )
    await user.click(
      within(form).getByRole('button', { name: copy.schedules.save })
    )

    await waitFor(() => expect(schedules.saved).toHaveLength(1))
    expect(schedules.saved[0]).toEqual({
      name: 'Weekly revenue',
      report: 'revenue',
      dimension: 'location',
      locationIds: [],
      recipientStaffIds: [session.staff.id, manager.id],
      cadence: 'weekly',
      day: 1,
    })
    expect(
      await within(form).findByText(copy.schedules.saved)
    ).toBeInTheDocument()
  })

  it('#9291 given a schedule, when the owner stops it, then it is deleted', async () => {
    signInAsStaff('OWNER')
    seedReports({ revenue: createReport() })
    seedStaffLogins([])
    const schedules = seedReportSchedules([createReportSchedule()])
    const { user } = renderReportsPage()

    const row = await screen.findByTestId(
      InsightsTestIds.SCHEDULE_ROW,
      {},
      LAZY_PAGE
    )
    expect(row).toHaveTextContent('Revenue, every Monday')
    await user.click(
      within(row).getByRole('button', { name: 'Stop Weekly revenue' })
    )

    await waitFor(() =>
      expect(schedules.deleted).toEqual(['d50000000000000000000501'])
    )
  })

  it('#9293 given a manager, when they schedule a report, then only they can receive it and the staff list is not read', async () => {
    signInAsStaff('MANAGER')
    seedReports({ revenue: createReport() })
    seedReportSchedules([])

    renderReportsPage()
    await table()

    const form = await screen.findByTestId(
      InsightsTestIds.SCHEDULE_FORM,
      {},
      LAZY_PAGE
    )
    expect(within(form).getAllByRole('checkbox')).toHaveLength(1)
    expect(
      within(form).getByRole('checkbox', { name: 'Me (Test manager)' })
    ).toBeChecked()
  })

  it('#9293 given a manager at one location, when they choose a location, then only the locations they work at are offered', async () => {
    signInAsStaff('MANAGER')
    seedReports({ revenue: createReport() })
    server.use(
      http.get(testApiUrl(`${API_ROUTES.organisationAdmin}/location`), () =>
        HttpResponse.json(
          createPaginatedLocations([
            createLocation(),
            createLocation({ id: 'd5000000000000000000002f', name: 'Cork' }),
          ])
        )
      )
    )

    renderReportsPage()
    await table()

    const picker = screen.getByLabelText(uiContent.insights.period.location)
    await waitFor(() =>
      expect(within(picker).getAllByRole('option')).toHaveLength(2)
    )
    expect(
      within(picker).queryByRole('option', { name: 'Cork' })
    ).not.toBeInTheDocument()
  })

  it('#9293 given a coach, when they open reports, then the page is not allowed and there is no Reports tab', async () => {
    signInAsStaff('COACH')

    renderReportsPage()

    expect(
      await screen.findByRole(
        'heading',
        { name: uiContent.staff.notAllowed.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.reports })
    ).not.toBeInTheDocument()
  })

  it('#9293 given an owner with Billing off, when they open reports, then revenue is not offered and retention is shown', async () => {
    signInAsStaff('OWNER')
    const asked = seedReports({
      retention: createReport({
        report: 'retention',
        dimension: undefined,
        rows: [createReportRow('joins', 4)],
      }),
    })

    renderReportsPage({ ...REPORTS_ON, Billing: false })

    await table()
    expect(
      screen.queryByRole('button', { name: copy.kinds.revenue })
    ).not.toBeInTheDocument()
    expect(asked).toHaveLength(1)
    const nav = screen.getByRole('navigation', { name: tabs.label })
    expect(
      within(nav).getByRole('link', { name: tabs.reports })
    ).toHaveAttribute('href', paths.adminReports.getHref())
  })

  it('#9290 given a period longer than a year, when the owner enters it, then no report is asked for and the limit is explained', async () => {
    signInAsStaff('OWNER')
    const asked = seedReports({ revenue: createReport() })
    const { user } = renderReportsPage()
    await table()
    const before = asked.length

    const from = screen.getByLabelText(uiContent.insights.period.from)
    await user.clear(from)
    await user.type(from, '2024-01-01')

    expect(
      await screen.findByText(uiContent.insights.period.invalid)
    ).toBeInTheDocument()
    expect(asked).toHaveLength(before)
  })
})
// ds-allow-hardcode:end
