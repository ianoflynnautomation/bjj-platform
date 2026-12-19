import { useState, type JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { useOrganisationAdmin } from '../hooks/useForecast'
import { ForecastView } from './forecast-view'
import { ForecastYearEnd } from './forecast-year-end'

const copy = uiContent.insights.forecast

/** Revenue each month to the financial year end, with its range and what-ifs (#9310 to #9312). */
export const ForecastPanel = function ForecastPanel(): JSX.Element {
  const staff = useStaff()
  const locations = useLocations()
  const owner = mayUse(staff, 'financialYearEnd')
  const settings = useOrganisationAdmin(owner)
  const [locationId, setLocationId] = useState('')
  // An owner works everywhere; a manager picks among the locations they work at.
  const open = (locations.data?.data ?? []).filter(
    location =>
      location.state === 'OPEN' &&
      (staff === null ||
        staff.role === 'OWNER' ||
        staff.locationIds.includes(location.id))
  )
  const locationIds = locationId === '' ? [] : [locationId]
  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'
  return (
    <section className="space-y-8" data-testid={InsightsTestIds.FORECAST}>
      <header className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      <label
        className="block text-sm font-medium text-fg sm:max-w-xs"
        htmlFor="forecast-location"
      >
        {copy.location}
        <select
          id="forecast-location"
          className={field}
          value={locationId}
          onChange={event => setLocationId(event.target.value)}
        >
          <option value="">{copy.allLocations}</option>
          {open.map(location => (
            <option key={location.id} value={location.id}>
              {location.name}
            </option>
          ))}
        </select>
      </label>
      <ForecastView key={locationId} locationIds={locationIds} />
      {owner && settings.data !== undefined && (
        <ForecastYearEnd
          settings={settings.data}
          dataTestId={InsightsTestIds.FORECAST_YEAR_END}
        />
      )}
    </section>
  )
}
