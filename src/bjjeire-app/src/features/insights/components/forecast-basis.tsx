import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import type { ForecastDto } from '@/types/insights'
import { fill, formatAmount } from '../utils/dashboard-format'
import { percentFromBasisPoints } from '../utils/forecast-format'

const copy = uiContent.insights.forecast

interface ForecastBasisProps {
  forecast: ForecastDto
}

/** What the forecast is based on: memberships, cancellation rate, joiners and packs (#9310). */
export const ForecastBasis = function ForecastBasis({
  forecast,
}: ForecastBasisProps): JSX.Element {
  const { basis } = forecast
  return (
    <section
      className="space-y-2 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={InsightsTestIds.FORECAST_BASIS}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.basis.heading}</h2>
      <ul className="list-disc space-y-1 pl-5 text-sm text-fg">
        <li>
          {fill(copy.basis.memberships, { count: String(basis.memberships) })}
        </li>
        <li>{fill(copy.basis.frozen, { count: String(basis.frozen) })}</li>
        <li>
          {fill(copy.basis.churnRate, {
            rate: percentFromBasisPoints(basis.churnRate),
          })}
        </li>
        <li>
          {fill(copy.basis.joiners, {
            count: new Intl.NumberFormat('en-IE', {
              maximumFractionDigits: 1,
            }).format(basis.joinersPerMonth),
          })}
        </li>
        {forecast.totals.map(series => (
          <li key={`joiner-${series.currency}`}>
            {fill(copy.basis.joinerValue, {
              amount: formatAmount(series.joinerValue, series.currency),
            })}
          </li>
        ))}
        {forecast.totals.map(series => (
          <li key={`packs-${series.currency}`}>
            {fill(copy.basis.packs, {
              amount: formatAmount(series.packsPerMonth, series.currency),
            })}
          </li>
        ))}
      </ul>
      <p className="text-sm text-fg-subtle">
        {fill(copy.basis.window, { count: String(basis.windowMonths) })}{' '}
        {copy.basis.excluded} {copy.thisMonthNote}
      </p>
    </section>
  )
}
