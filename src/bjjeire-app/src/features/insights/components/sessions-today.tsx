import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import type { DashboardRowDto } from '@/types/insights'
import { sessionTime } from '../utils/dashboard-format'

const copy = uiContent.insights.dashboard.sessions

const headClass =
  'px-3 py-2 text-left text-xs font-semibold uppercase tracking-wider text-fg-subtle'
const numberHeadClass = `${headClass} text-right`
const cellClass = 'px-3 py-3 text-sm text-fg'
const numberClass = 'px-3 py-3 text-right text-sm text-fg tabular-nums'
// Scrolls sideways on a phone; its frame takes focus so the keyboard can scroll it (#9194).
const tableFrame =
  'overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'

interface SessionsTodayProps {
  sessions: DashboardRowDto[]
  dataTestId?: string
  rowTestId?: string
}

/**
 * Today's classes with check-ins and bookings (#9280). A column appears only
 * when its feature is on somewhere, because the API leaves the value out where
 * it is off (#9283).
 */
export const SessionsToday = function SessionsToday({
  sessions,
  dataTestId,
  rowTestId,
}: SessionsTodayProps): JSX.Element {
  const showCheckIns = sessions.some(row => row.checkIns !== undefined)
  const showBooked = sessions.some(row => row.booked !== undefined)
  return (
    <section className="space-y-3" data-testid={dataTestId}>
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {sessions.length === 0 ? (
        <p className="text-sm text-fg-subtle">{copy.empty}</p>
      ) : (
        <div className={tableFrame} tabIndex={0}>
          <table className="min-w-full divide-y divide-hairline">
            <caption className="sr-only">{copy.heading}</caption>
            <thead>
              <tr>
                <th scope="col" className={headClass}>
                  {copy.time}
                </th>
                <th scope="col" className={headClass}>
                  {copy.class}
                </th>
                {showCheckIns && (
                  <th scope="col" className={numberHeadClass}>
                    {copy.checkIns}
                  </th>
                )}
                {showBooked && (
                  <th scope="col" className={numberHeadClass}>
                    {copy.booked}
                  </th>
                )}
                <th scope="col" className={numberHeadClass}>
                  {copy.capacity}
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {sessions.map(row => (
                <tr key={row.id} data-testid={rowTestId}>
                  <td className={`${cellClass} tabular-nums`}>
                    {sessionTime(row.startsAt, row.endsAt)}
                  </td>
                  <td className={cellClass}>{row.label ?? copy.unnamed}</td>
                  {showCheckIns && (
                    <td className={numberClass}>{row.checkIns ?? ''}</td>
                  )}
                  {showBooked && (
                    <td className={numberClass}>{row.booked ?? ''}</td>
                  )}
                  <td className={numberClass}>
                    {row.capacity ?? copy.noLimit}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
