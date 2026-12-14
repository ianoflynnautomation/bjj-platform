import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useClasses, useSessions } from '../hooks/useGymAdmin'

const copy = uiContent.gym.timetable

export const TimetablePanel = function TimetablePanel(): JSX.Element {
  const classes = useClasses()
  const classRows = classes.data?.data ?? []
  const locationIds = classRows
    .map(gymClass => gymClass.locationId)
    .filter((id, index, ids) => ids.indexOf(id) === index)
    .sort()
  const sessions = useSessions(locationIds)
  const sessionRows = sessions.data ?? []
  const pending =
    classes.isPending || (locationIds.length > 0 && sessions.isPending)
  const failed = classes.isError || sessions.isError

  return (
    <section className="space-y-8" data-testid={GymTestIds.TIMETABLE}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {pending && <LoadingState message={copy.heading} />}
      {failed && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => {
            void classes.refetch()
            void sessions.refetch()
          }}
        />
      )}
      {!pending && !failed && classRows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {classRows.length > 0 && (
        <ul aria-label={copy.classesLabel} className="space-y-2">
          {classRows.map(gymClass => (
            <li
              key={gymClass.id}
              data-testid={GymTestIds.CLASS_ROW}
              className="text-sm font-semibold text-fg"
            >
              {gymClass.name}
            </li>
          ))}
        </ul>
      )}
      {!pending && !failed && (
        <div className="space-y-2">
          <h2 className="text-xl font-bold text-fg">{copy.sessionsHeading}</h2>
          {sessionRows.length === 0 && (
            <p className="text-sm text-fg-muted">{copy.sessionsEmpty}</p>
          )}
          {sessionRows.length > 0 && (
            <ul aria-label={copy.sessionsLabel} className="space-y-2">
              {sessionRows.map(session => (
                <li
                  key={session.id}
                  data-testid={GymTestIds.SESSION_ROW}
                  className="text-sm text-fg"
                >
                  {session.startsAt}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </section>
  )
}
