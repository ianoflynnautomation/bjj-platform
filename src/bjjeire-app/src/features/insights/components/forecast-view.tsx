import { isAxiosError } from 'axios'
import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { useForecast, useTryForecast } from '../hooks/useForecast'
import { fill } from '../utils/dashboard-format'
import { longDate, runsToDate } from '../utils/forecast-format'
import { ForecastBasis } from './forecast-basis'
import { ForecastChart } from './forecast-chart'
import { ForecastTable } from './forecast-table'
import { ForecastWhatIf } from './forecast-what-if'

const copy = uiContent.insights.forecast

interface ForecastViewProps {
  locationIds: string[]
}

function notOn(error: unknown): boolean {
  return isAxiosError(error) && error.response?.status === 404
}

/** One forecast for a set of locations, with its what-ifs beside it (#9310 to #9312). */
export const ForecastView = function ForecastView({
  locationIds,
}: ForecastViewProps): JSX.Element {
  const forecast = useForecast(locationIds)
  const tryIt = useTryForecast()
  if (notOn(forecast.error)) {
    return (
      <p className="rounded-xl bg-surface-solid p-4 text-sm text-fg-muted ring-1 ring-hairline">
        {copy.notOn}
      </p>
    )
  }
  if (forecast.isPending) {
    return <LoadingState />
  }
  if (forecast.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void forecast.refetch()}
      />
    )
  }
  const data = forecast.data
  const whatIf = tryIt.data?.whatIf
  const nextYearShown = [...data.totals, ...data.locations].some(series =>
    series.months.some(month => month.nextYear)
  )
  const newLocations = data.locations.filter(location => location.noHistory)
  const based = new Set(data.totals.map(series => series.currency))
  // A new location tried in a currency with no forecast yet has no base to sit beside.
  const openingOnly = (whatIf?.totals ?? []).filter(
    series => !based.has(series.currency)
  )
  const currencies = [
    ...new Set([
      ...data.totals.map(series => series.currency),
      ...data.locations.map(location => location.currency),
    ]),
  ]
  return (
    <div className="space-y-8">
      <p className="text-sm text-fg-muted">
        {fill(copy.runsTo, {
          date: runsToDate(data.financialYearEnd, data.throughMonth),
          madeOn: longDate(data.madeOn),
        })}
      </p>
      {data.uncertain && (
        <p
          className="rounded-xl bg-surface-solid p-4 text-sm text-fg ring-1 ring-border-strong"
          role="status"
          data-testid={InsightsTestIds.FORECAST_UNCERTAIN}
        >
          {copy.uncertain}
        </p>
      )}
      {nextYearShown && (
        <p className="text-sm text-fg-muted">{copy.nextYearNote}</p>
      )}
      {data.totals.map(series => {
        const changed = whatIf?.totals.find(
          other => other.currency === series.currency
        )?.months
        return (
          <section key={series.currency} className="space-y-4">
            <ForecastChart
              currency={series.currency}
              months={series.months}
              whatIf={changed}
            />
            <ForecastTable
              caption={fill(copy.tableCaption, { currency: series.currency })}
              currency={series.currency}
              months={series.months}
              whatIf={changed}
              rowTestId={InsightsTestIds.FORECAST_ROW}
            />
          </section>
        )
      })}
      {openingOnly.map(series => (
        <ForecastTable
          key={series.currency}
          caption={fill(copy.whatIfOnlyCaption, { currency: series.currency })}
          currency={series.currency}
          months={series.months}
        />
      ))}
      <ForecastWhatIf
        locationIds={locationIds}
        currencies={currencies}
        pending={tryIt.isPending}
        failed={tryIt.isError}
        tried={whatIf !== undefined}
        onTry={command => tryIt.mutate(command)}
        onClear={() => tryIt.reset()}
        dataTestId={InsightsTestIds.FORECAST_WHAT_IF}
      />
      <ForecastBasis forecast={data} />
      {newLocations.length > 0 && (
        <section
          className="space-y-4"
          data-testid={InsightsTestIds.FORECAST_NEW_LOCATION}
        >
          <h2 className="text-lg font-semibold text-fg">
            {copy.noHistory.heading}
          </h2>
          <p className="text-sm text-fg-subtle">{copy.noHistory.intro}</p>
          {newLocations.map(location => (
            <ForecastTable
              key={location.locationId}
              caption={fill(copy.noHistory.caption, {
                location: location.name ?? location.locationId,
              })}
              currency={location.currency}
              months={location.months}
            />
          ))}
        </section>
      )}
    </div>
  )
}
