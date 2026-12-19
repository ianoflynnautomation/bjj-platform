import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { LAZY_PAGE } from '@/features/admin/testing/admin-test-helpers'
import {
  FORECAST_ON,
  renderForecastPage,
  seedForecast,
  seedForecastWhatIf,
  seedOrganisationYearEnd,
} from '@/features/insights/testing/insights-test-helpers'
import {
  createForecast,
  createForecastMonth,
  createForecastSeries,
} from '@/testing/factories/insights.factory'
import { signInAsStaff } from '@/testing/staff-session'

const copy = uiContent.insights.forecast
const { tabs } = uiContent.admin

async function rows(): Promise<HTMLElement[]> {
  return screen.findAllByTestId(InsightsTestIds.FORECAST_ROW, {}, LAZY_PAGE)
}

// ds-allow-hardcode:start: issue numbers, months and amounts in test titles and assertions, not colours
describe('revenue forecast', () => {
  it('#9310 given Revenue forecasting and Billing, when an owner opens the forecast, then each month to the year end shows its expected revenue, range and basis', async () => {
    signInAsStaff('OWNER')
    seedForecast(createForecast())
    seedOrganisationYearEnd({ month: 7, day: 31 })

    renderForecastPage()

    const months = await rows()
    expect(months).toHaveLength(3)
    expect(months[1]).toHaveTextContent('June 2026')
    expect(months[1]).toHaveTextContent('€20,000.00')
    expect(months[1]).toHaveTextContent('€18,000.00 to €21,500.00')
    expect(
      screen.getByRole('table', { name: 'Expected revenue each month in EUR' })
    ).toBeInTheDocument()
    expect(
      screen.getByText(
        'To the financial year end, 31 July 2026. Made on 31 May 2026.'
      )
    ).toBeInTheDocument()
    const basis = screen.getByTestId(InsightsTestIds.FORECAST_BASIS)
    expect(basis).toHaveTextContent(
      'Memberships renewing on their own schedule: 312'
    )
    expect(basis).toHaveTextContent('Monthly cancellation rate: 2.5%')
    expect(basis).toHaveTextContent('Members joining a month: 8.5')
    expect(basis).toHaveTextContent('last 12 months')
    expect(
      screen.queryByTestId(InsightsTestIds.FORECAST_UNCERTAIN)
    ).not.toBeInTheDocument()
  })

  it('#9310 given the last month of the financial year, when the forecast loads, then the months of the next year are marked', async () => {
    signInAsStaff('MANAGER')
    seedForecast(
      createForecast({
        financialYearEnd: { month: 5, day: 31 },
        throughMonth: '2027-05',
        totals: [
          createForecastSeries({
            months: [
              createForecastMonth({ month: '2026-05' }),
              createForecastMonth({ month: '2026-06', nextYear: true }),
            ],
          }),
        ],
      })
    )

    renderForecastPage()

    const months = await rows()
    expect(months[0]).not.toHaveTextContent(copy.nextYear)
    expect(months[1]).toHaveTextContent(copy.nextYear)
    expect(screen.getByText(copy.nextYearNote)).toBeInTheDocument()
  })

  it('#9310 given a location opened this month, when the forecast loads, then it is shown on its own as having no history', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    seedForecast(
      createForecast({
        locations: [
          {
            locationId: 'd5000000000000000000002f',
            name: 'Cork',
            currency: 'EUR',
            noHistory: true,
            months: [createForecastMonth({ expected: 400_000 })],
          },
        ],
      })
    )

    renderForecastPage()

    const cork = await screen.findByTestId(
      InsightsTestIds.FORECAST_NEW_LOCATION,
      {},
      LAZY_PAGE
    )
    expect(cork).toHaveTextContent(copy.noHistory.intro)
    expect(
      within(cork).getByRole('table', { name: 'Scheduled renewals at Cork' })
    ).toHaveTextContent('€4,000.00')
  })

  it('#9311 given under three months of history, when the forecast loads, then it says the forecast is uncertain and why', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    seedForecast(
      createForecast({
        uncertain: true,
        reasons: ['historyShort'],
        historyMonths: 1,
      })
    )

    renderForecastPage()

    expect(
      await screen.findByTestId(
        InsightsTestIds.FORECAST_UNCERTAIN,
        {},
        LAZY_PAGE
      )
    ).toHaveTextContent(copy.uncertain)
  })

  it('#9312 given the forecast, when the owner tries a price rise, then its effect shows beside the base and only the change is sent', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    seedForecast(createForecast())
    const sent = seedForecastWhatIf(
      createForecast({
        whatIf: {
          changes: { pricePercent: 10 },
          totals: [
            createForecastSeries({
              months: [
                createForecastMonth({ month: '2026-05', expected: 120_000 }),
                createForecastMonth({ expected: 2_200_000 }),
                createForecastMonth({ month: '2026-07', expected: 2_255_000 }),
              ],
            }),
          ],
        },
      })
    )
    const { user } = renderForecastPage()
    await rows()

    const form = screen.getByTestId(InsightsTestIds.FORECAST_WHAT_IF)
    const price = within(form).getByLabelText(copy.tryIt.price)
    await user.clear(price)
    await user.type(price, '10')
    await user.click(
      within(form).getByRole('button', { name: copy.tryIt.submit })
    )

    await waitFor(() =>
      expect(
        screen.getAllByRole('columnheader', { name: copy.whatIf })
      ).toHaveLength(1)
    )
    expect(sent[0]).toEqual({
      locationIds: [],
      pricePercent: 10,
      joinersPercent: 0,
      cancellationsPercent: 0,
    })
    const months = await rows()
    expect(months[1]).toHaveTextContent('€20,000.00')
    expect(months[1]).toHaveTextContent('€22,000.00')

    await user.click(screen.getByRole('button', { name: copy.tryIt.clear }))
    expect(
      screen.queryByRole('columnheader', { name: copy.whatIf })
    ).not.toBeInTheDocument()
  })

  it('#9312 given a new location to try, when the owner adds it, then its opening month, joiners and price are sent in minor units', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    seedForecast(createForecast())
    const sent = seedForecastWhatIf(createForecast())
    const { user } = renderForecastPage()
    await rows()

    const form = screen.getByTestId(InsightsTestIds.FORECAST_WHAT_IF)
    await user.click(within(form).getByLabelText(copy.tryIt.addLocation))
    await user.type(within(form).getByLabelText(copy.tryIt.opensIn), '2026-07')
    const joiners = within(form).getByLabelText(copy.tryIt.joinersPerMonth)
    await user.clear(joiners)
    await user.type(joiners, '12')
    const priceField = within(form).getByLabelText('Monthly price (EUR)')
    await user.clear(priceField)
    await user.type(priceField, '55')
    await user.click(
      within(form).getByRole('button', { name: copy.tryIt.submit })
    )

    await waitFor(() => expect(sent).toHaveLength(1))
    expect(sent[0]).toMatchObject({
      newLocation: {
        opensIn: '2026-07',
        joinersPerMonth: 12,
        monthlyPrice: 5500,
        currency: 'EUR',
      },
    })
  })

  it('#9312 given a new location in a currency with no forecast yet, when the owner tries it, then its currency is sent and its effect shows on its own', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    const belfast = {
      locationId: 'd5000000000000000000003f',
      name: 'Belfast',
      currency: 'GBP',
      noHistory: true,
      months: [createForecastMonth({ expected: 0 })],
    }
    seedForecast(createForecast({ locations: [belfast] }))
    const sent = seedForecastWhatIf(
      createForecast({
        locations: [belfast],
        whatIf: {
          changes: {},
          totals: [
            createForecastSeries({
              currency: 'GBP',
              months: [
                createForecastMonth({
                  expected: 240_000,
                  low: 240_000,
                  high: 240_000,
                }),
              ],
            }),
          ],
        },
      })
    )
    const { user } = renderForecastPage()
    await rows()

    const form = screen.getByTestId(InsightsTestIds.FORECAST_WHAT_IF)
    await user.click(within(form).getByLabelText(copy.tryIt.addLocation))
    await user.type(within(form).getByLabelText(copy.tryIt.opensIn), '2026-07')
    await user.selectOptions(
      within(form).getByLabelText(copy.tryIt.currency),
      'GBP'
    )
    await user.click(
      within(form).getByRole('button', { name: copy.tryIt.submit })
    )

    await waitFor(() => expect(sent).toHaveLength(1))
    expect(sent[0]).toMatchObject({ newLocation: { currency: 'GBP' } })
    expect(
      await screen.findByRole('table', { name: 'With your changes in GBP' })
    ).toHaveTextContent('£2,400.00')
  })

  it('#9310 given only new locations in the last month of the financial year, when the forecast loads, then the next-year note still shows', async () => {
    signInAsStaff('MANAGER')
    seedForecast(
      createForecast({
        totals: [],
        locations: [
          {
            locationId: 'd5000000000000000000002f',
            name: 'Cork',
            currency: 'EUR',
            noHistory: true,
            months: [
              createForecastMonth({ month: '2026-12' }),
              createForecastMonth({ month: '2027-01', nextYear: true }),
            ],
          },
        ],
      })
    )

    renderForecastPage()

    expect(
      await screen.findByText(copy.nextYearNote, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('#9310 given the owner, when they set the financial year end, then it is saved with the settings version and only the owner is offered it', async () => {
    signInAsStaff('OWNER')
    const saved = seedOrganisationYearEnd()
    seedForecast(createForecast())
    const { user } = renderForecastPage()
    await rows()

    const yearEnd = screen.getByTestId(InsightsTestIds.FORECAST_YEAR_END)
    await waitFor(() =>
      expect(within(yearEnd).getByLabelText(copy.yearEnd.month)).toHaveValue(
        '12'
      )
    )
    await user.selectOptions(
      within(yearEnd).getByLabelText(copy.yearEnd.month),
      '6'
    )
    const day = within(yearEnd).getByLabelText(copy.yearEnd.day)
    await user.clear(day)
    await user.type(day, '30')
    await user.click(
      within(yearEnd).getByRole('button', { name: copy.yearEnd.save })
    )

    await waitFor(() => expect(saved).toHaveLength(1))
    expect(saved[0]).toEqual({ month: 6, day: 30, version: 3 })
    expect(
      await within(
        screen.getByTestId(InsightsTestIds.FORECAST_YEAR_END)
      ).findByRole('status')
    ).toHaveTextContent('Saved. The forecast now runs to 30 June.')
  })

  it('#9310 given a manager, when they open the forecast, then they see it and the Forecast tab, but cannot set the year end', async () => {
    signInAsStaff('MANAGER')
    seedForecast(createForecast())

    renderForecastPage()

    await rows()
    expect(
      screen.getByRole('link', { name: tabs.forecast })
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(InsightsTestIds.FORECAST_YEAR_END)
    ).not.toBeInTheDocument()
  })

  it('#9310 given a coach, when they open the forecast, then the page is not allowed and there is no Forecast tab', async () => {
    signInAsStaff('COACH')

    renderForecastPage()

    expect(
      await screen.findByRole(
        'heading',
        { name: uiContent.staff.notAllowed.heading },
        LAZY_PAGE
      )
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.forecast })
    ).not.toBeInTheDocument()
  })

  it('#9310 given Revenue forecasting is off, when an owner opens admin, then there is no Forecast tab and the page shows nothing', async () => {
    signInAsStaff('OWNER')

    renderForecastPage({ ...FORECAST_ON, RevenueForecasting: false })

    await screen.findByRole('link', { name: tabs.members }, LAZY_PAGE)
    expect(
      screen.queryByRole('link', { name: tabs.forecast })
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(InsightsTestIds.FORECAST)
    ).not.toBeInTheDocument()
  })

  it('#9310 given Billing is off everywhere in scope, when the forecast loads, then it says so', async () => {
    signInAsStaff('OWNER')
    seedOrganisationYearEnd()
    seedForecast(404)

    renderForecastPage()

    expect(
      await screen.findByText(copy.notOn, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })
})
// ds-allow-hardcode:end
