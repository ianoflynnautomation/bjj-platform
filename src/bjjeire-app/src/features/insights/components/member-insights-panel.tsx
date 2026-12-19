import { useState, type JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { InsightsTestIds } from '@/constants/insightsDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { cn } from '@/lib/cn'
import {
  HEALTH_LABELS,
  type MemberHealthRowDto,
  type MemberInsightsDto,
} from '@/types/insights'
import { useMemberInsights } from '../hooks/useMemberInsights'
import { fill } from '../utils/dashboard-format'
import { longDate } from '../utils/forecast-format'
import {
  labelText,
  reasonText,
  rowLabel,
} from '../utils/member-insights-format'
import { MemberHealthDetail } from './member-health-detail'
import { MemberInsightsLookBack } from './member-insights-look-back'

const copy = uiContent.insights.memberInsights

type Filter = (typeof HEALTH_LABELS)[number] | 'optedOut' | 'all'

function shown(row: MemberHealthRowDto, filter: Filter): boolean {
  if (filter === 'all') {
    return true
  }
  if (filter === 'optedOut') {
    return row.optedOut
  }
  return !row.optedOut && row.label === filter
}

interface FilterButtonsProps {
  insights: MemberInsightsDto
  filter: Filter
  onChange: (filter: Filter) => void
}

const FilterButtons = function FilterButtons({
  insights,
  filter,
  onChange,
}: FilterButtonsProps): JSX.Element {
  const options: { value: Filter; label: string }[] = [
    ...HEALTH_LABELS.map(label => ({
      value: label,
      label: fill(copy.filter, {
        label: labelText(label),
        count: String(insights.counts[label]),
      }),
    })),
    {
      value: 'optedOut',
      label: fill(copy.filter, {
        label: copy.labels.optedOut,
        count: String(insights.counts.optedOut),
      }),
    },
    { value: 'all', label: copy.all },
  ]
  return (
    <div
      role="group"
      aria-label={copy.filterLabel}
      className="flex flex-wrap gap-2"
    >
      {options.map(option => (
        <button
          key={option.value}
          type="button"
          aria-pressed={filter === option.value}
          onClick={() => onChange(option.value)}
          className={cn(
            'rounded-full border px-3 py-1 text-sm font-medium transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus',
            filter === option.value
              ? 'border-accent bg-accent-subtle text-accent'
              : 'border-hairline bg-surface-solid text-fg hover:text-accent'
          )}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}

interface HealthTableProps {
  rows: MemberHealthRowDto[]
  onSelect: (memberId: string) => void
}

const HealthTable = function HealthTable({
  rows,
  onSelect,
}: HealthTableProps): JSX.Element {
  if (rows.length === 0) {
    return <p className="text-sm text-fg-muted">{copy.empty}</p>
  }
  return (
    <div className="overflow-x-auto rounded-xl ring-1 ring-hairline">
      <table className="min-w-full divide-y divide-hairline text-left text-sm">
        <caption className="sr-only">{copy.tableCaption}</caption>
        <thead className="bg-surface-solid text-fg-muted">
          <tr>
            <th scope="col" className="px-4 py-2 font-medium">
              {copy.member}
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              {copy.label}
            </th>
            <th scope="col" className="px-4 py-2 font-medium">
              {copy.reasons}
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {rows.map(row => (
            <tr
              key={row.memberId}
              data-testid={InsightsTestIds.MEMBER_HEALTH_ROW}
            >
              <td className="px-4 py-2 text-fg">
                {row.optedOut ? (
                  row.name
                ) : (
                  <button
                    type="button"
                    className="rounded-sm font-semibold text-accent underline-offset-2 transition-colors hover:text-accent-hover hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                    aria-label={fill(copy.show, { name: row.name })}
                    onClick={() => onSelect(row.memberId)}
                  >
                    {row.name}
                  </button>
                )}
              </td>
              <td className="px-4 py-2 text-fg">{rowLabel(row)}</td>
              <td className="px-4 py-2 text-fg-muted">
                {row.reasons.map(reasonText).join('; ')}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** Who is thriving and who is drifting, at the locations the staff member works at (#9320 to #9324). */
export const MemberInsightsPanel = function MemberInsightsPanel(): JSX.Element {
  const staff = useStaff()
  // Only an owner or a manager may read the locations list; anyone else sees all their locations.
  const locations = useLocations(mayUse(staff, 'locations'))
  const [locationId, setLocationId] = useState('')
  const [filter, setFilter] = useState<Filter>('drifting')
  const [selected, setSelected] = useState<string | null>(null)
  const insights = useMemberInsights(locationId)
  const open = (locations.data?.data ?? []).filter(
    location =>
      location.state === 'OPEN' &&
      (staff === null ||
        staff.role === 'OWNER' ||
        staff.locationIds.includes(location.id))
  )
  const data = insights.data
  const field =
    'mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'

  function handleLocation(next: string): void {
    setLocationId(next)
    setSelected(null)
  }

  return (
    <section
      className="space-y-8"
      data-testid={InsightsTestIds.MEMBER_INSIGHTS}
    >
      <header className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      <label
        className="block text-sm font-medium text-fg sm:max-w-xs"
        htmlFor="member-insights-location"
      >
        {copy.location}
        <select
          id="member-insights-location"
          className={field}
          value={locationId}
          onChange={event => handleLocation(event.target.value)}
        >
          <option value="">{copy.allLocations}</option>
          {open.map(location => (
            <option key={location.id} value={location.id}>
              {location.name}
            </option>
          ))}
        </select>
      </label>
      {insights.isPending && <LoadingState />}
      {insights.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void insights.refetch()}
        />
      )}
      {data !== undefined && (
        <div className="space-y-4">
          <p className="text-sm text-fg-muted">
            {data.computedOn
              ? fill(copy.computedOn, { date: longDate(data.computedOn) })
              : copy.notYet}
          </p>
          <FilterButtons insights={data} filter={filter} onChange={setFilter} />
          <HealthTable
            rows={data.members.filter(row => shown(row, filter))}
            onSelect={setSelected}
          />
        </div>
      )}
      {selected !== null && (
        <MemberHealthDetail
          key={selected}
          memberId={selected}
          onClose={() => setSelected(null)}
          dataTestId={InsightsTestIds.MEMBER_HEALTH}
        />
      )}
      <MemberInsightsLookBack
        key={locationId}
        locationId={locationId}
        dataTestId={InsightsTestIds.MEMBER_INSIGHTS_LOOK_BACK}
      />
    </section>
  )
}
