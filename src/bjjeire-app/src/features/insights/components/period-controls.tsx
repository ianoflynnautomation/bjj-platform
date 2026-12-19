import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { LocationDto } from '@/types/organisation'

const copy = uiContent.insights.period

interface PeriodControlsProps {
  from: string
  to: string
  locationId: string
  locations: LocationDto[]
  onChange: (next: { from: string; to: string; locationId: string }) => void
  idPrefix: string
}

/** The period, first and last day, and one location or all of the staff member's. */
export const PeriodControls = function PeriodControls({
  from,
  to,
  locationId,
  locations,
  onChange,
  idPrefix,
}: PeriodControlsProps): JSX.Element {
  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <label
        className="text-sm font-medium text-fg"
        htmlFor={`${idPrefix}-from`}
      >
        {copy.from}
        <input
          id={`${idPrefix}-from`}
          type="date"
          className={field}
          value={from}
          onChange={event =>
            onChange({ from: event.target.value, to, locationId })
          }
        />
      </label>
      <label className="text-sm font-medium text-fg" htmlFor={`${idPrefix}-to`}>
        {copy.to}
        <input
          id={`${idPrefix}-to`}
          type="date"
          className={field}
          value={to}
          onChange={event =>
            onChange({ from, to: event.target.value, locationId })
          }
        />
      </label>
      <label
        className="text-sm font-medium text-fg"
        htmlFor={`${idPrefix}-location`}
      >
        {copy.location}
        <select
          id={`${idPrefix}-location`}
          className={field}
          value={locationId}
          onChange={event =>
            onChange({ from, to, locationId: event.target.value })
          }
        >
          <option value="">{copy.allLocations}</option>
          {locations.map(location => (
            <option key={location.id} value={location.id}>
              {location.name}
            </option>
          ))}
        </select>
      </label>
    </div>
  )
}
