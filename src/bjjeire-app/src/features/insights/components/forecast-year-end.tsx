import { isAxiosError } from 'axios'
import { useState, type SyntheticEvent, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import type { OrganisationAdminDto } from '@/types/organisation'
import { useSaveFinancialYearEnd } from '../hooks/useForecast'
import { fill } from '../utils/dashboard-format'
import { dayAndMonth, monthOfYear } from '../utils/forecast-format'

const copy = uiContent.insights.forecast.yearEnd
const MONTHS = Array.from({ length: 12 }, (_, index) => index + 1)

interface ForecastYearEndProps {
  settings: OrganisationAdminDto
  dataTestId?: string
}

/** The owner sets the financial year end the forecast runs to (#9310). */
export const ForecastYearEnd = function ForecastYearEnd({
  settings,
  dataTestId,
}: ForecastYearEndProps): JSX.Element {
  const [month, setMonth] = useState(String(settings.financialYearEnd.month))
  const [day, setDay] = useState(String(settings.financialYearEnd.day))
  const save = useSaveFinancialYearEnd()
  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  const label = 'text-sm font-medium text-fg'

  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    save.mutate({
      month: Number(month),
      day: Number(day),
      version: settings.version,
    })
  }

  const conflict =
    isAxiosError(save.error) && save.error.response?.status === 409
  return (
    <form
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      onSubmit={submit}
      data-testid={dataTestId}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      <div className="grid grid-cols-2 gap-4 sm:max-w-md">
        <label className={label} htmlFor="year-end-month">
          {copy.month}
          <select
            id="year-end-month"
            className={field}
            value={month}
            onChange={event => setMonth(event.target.value)}
          >
            {MONTHS.map(value => (
              <option key={value} value={String(value)}>
                {monthOfYear(value)}
              </option>
            ))}
          </select>
        </label>
        <label className={label} htmlFor="year-end-day">
          {copy.day}
          <input
            id="year-end-day"
            type="number"
            min={1}
            max={31}
            required
            className={field}
            value={day}
            onChange={event => setDay(event.target.value)}
          />
        </label>
      </div>
      <Button type="submit" disabled={save.isPending}>
        {copy.save}
      </Button>
      {save.isSuccess && (
        <p className="text-sm text-fg-muted" role="status">
          {fill(copy.saved, { date: dayAndMonth(save.data.financialYearEnd) })}
        </p>
      )}
      {save.isError && (
        <p className="text-sm text-fg-muted" role="alert">
          {conflict ? copy.conflict : copy.failed}
        </p>
      )}
    </form>
  )
}
