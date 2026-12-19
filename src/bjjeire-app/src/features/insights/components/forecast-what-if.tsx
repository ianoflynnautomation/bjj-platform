import { useState, type SyntheticEvent, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import type { ForecastWhatIfCommand } from '@/types/insights'
import { fill } from '../utils/dashboard-format'

const copy = uiContent.insights.forecast.tryIt

interface ForecastWhatIfProps {
  locationIds: string[]
  /** The currencies of the locations in scope; the first is the default for a new location. */
  currencies: string[]
  pending: boolean
  failed: boolean
  tried: boolean
  onTry: (command: ForecastWhatIfCommand) => void
  onClear: () => void
  dataTestId?: string
}

function whole(value: string): number {
  const parsed = Number.parseInt(value, 10)
  return Number.isNaN(parsed) ? 0 : parsed
}

/** Price, joiner, cancellation and new-location changes, sent to be worked out beside the forecast (#9312). */
export const ForecastWhatIf = function ForecastWhatIf({
  locationIds,
  currencies,
  pending,
  failed,
  tried,
  onTry,
  onClear,
  dataTestId,
}: ForecastWhatIfProps): JSX.Element {
  const [price, setPrice] = useState('0')
  const [joiners, setJoiners] = useState('0')
  const [cancellations, setCancellations] = useState('0')
  const [addLocation, setAddLocation] = useState(false)
  const [opensIn, setOpensIn] = useState('')
  const [perMonth, setPerMonth] = useState('10')
  const [monthlyPrice, setMonthlyPrice] = useState('60')
  const [currency, setCurrency] = useState(currencies[0] ?? 'EUR')
  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  const label = 'text-sm font-medium text-fg'

  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    const command: ForecastWhatIfCommand = {
      locationIds,
      pricePercent: whole(price),
      joinersPercent: whole(joiners),
      cancellationsPercent: whole(cancellations),
    }
    if (addLocation) {
      command.newLocation = {
        opensIn,
        joinersPerMonth: whole(perMonth),
        monthlyPrice: Math.round(Number(monthlyPrice) * 100),
        currency,
      }
    }
    onTry(command)
  }

  return (
    <form
      className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      onSubmit={submit}
      data-testid={dataTestId}
    >
      <div className="space-y-1">
        <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </div>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <label className={label} htmlFor="forecast-price">
          {copy.price}
          <input
            id="forecast-price"
            type="number"
            min={-50}
            max={100}
            className={field}
            value={price}
            onChange={event => setPrice(event.target.value)}
          />
        </label>
        <label className={label} htmlFor="forecast-joiners">
          {copy.joiners}
          <input
            id="forecast-joiners"
            type="number"
            min={-100}
            max={200}
            className={field}
            value={joiners}
            onChange={event => setJoiners(event.target.value)}
          />
        </label>
        <label className={label} htmlFor="forecast-cancellations">
          {copy.cancellations}
          <input
            id="forecast-cancellations"
            type="number"
            min={-100}
            max={200}
            className={field}
            value={cancellations}
            onChange={event => setCancellations(event.target.value)}
          />
        </label>
      </div>
      <label
        className={`${label} flex items-center gap-2`}
        htmlFor="forecast-add-location"
      >
        <input
          id="forecast-add-location"
          type="checkbox"
          checked={addLocation}
          onChange={event => setAddLocation(event.target.checked)}
        />
        {copy.addLocation}
      </label>
      {addLocation && (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
          <label className={label} htmlFor="forecast-opens-in">
            {copy.opensIn}
            <input
              id="forecast-opens-in"
              type="month"
              required
              className={field}
              value={opensIn}
              onChange={event => setOpensIn(event.target.value)}
            />
          </label>
          <label className={label} htmlFor="forecast-per-month">
            {copy.joinersPerMonth}
            <input
              id="forecast-per-month"
              type="number"
              min={1}
              max={1000}
              required
              className={field}
              value={perMonth}
              onChange={event => setPerMonth(event.target.value)}
            />
          </label>
          <label className={label} htmlFor="forecast-monthly-price">
            {fill(copy.monthlyPrice, { currency })}
            <input
              id="forecast-monthly-price"
              type="number"
              min={0}
              step="0.01"
              required
              className={field}
              value={monthlyPrice}
              onChange={event => setMonthlyPrice(event.target.value)}
            />
          </label>
          <label className={label} htmlFor="forecast-currency">
            {copy.currency}
            <select
              id="forecast-currency"
              className={field}
              value={currency}
              onChange={event => setCurrency(event.target.value)}
            >
              {(currencies.length > 0 ? currencies : ['EUR']).map(code => (
                <option key={code} value={code}>
                  {code}
                </option>
              ))}
            </select>
          </label>
        </div>
      )}
      {failed && (
        <p className="text-sm text-fg-muted" role="alert">
          {copy.failed}
        </p>
      )}
      <div className="flex flex-wrap gap-3">
        <Button type="submit" disabled={pending}>
          {copy.submit}
        </Button>
        {tried && (
          <Button type="button" variant="outline" onClick={onClear}>
            {copy.clear}
          </Button>
        )}
      </div>
    </form>
  )
}
