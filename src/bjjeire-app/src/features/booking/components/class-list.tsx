import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import { useCancelForMember, useClassList } from '../hooks/useBooking'

const copy = uiContent.booking.admin
const states = uiContent.booking.mine.states
const OPEN_STATES = ['booked', 'waitlisted']

interface ClassListProps {
  sessionId: string
}

/** Who is booked into one class, trials marked, the waitlist in order (#9241). */
export const ClassList = function ClassList({
  sessionId,
}: ClassListProps): JSX.Element {
  const list = useClassList(sessionId)
  const cancel = useCancelForMember(sessionId)
  const [failed, setFailed] = useState(false)

  if (list.isPending) {
    return <LoadingState message={copy.classListHeading} />
  }
  if (list.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void list.refetch()}
      />
    )
  }
  const rows = list.data
  return (
    <div className="space-y-2">
      {failed && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.cancelFailed}
        </p>
      )}
      {rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.emptyList}</p>
      )}
      <ul
        aria-label={copy.classListLabel}
        className="space-y-2"
        data-testid={BookingTestIds.CLASS_LIST}
      >
        {rows.map(row => (
          <li
            key={row.id}
            data-testid={BookingTestIds.CLASS_LIST_ROW}
            className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border p-3"
          >
            <span className="text-sm text-fg">
              {row.memberName}
              {row.trial ? ` · ${copy.trial}` : ''}
              {' · '}
              {states[row.state] ?? row.state}
              {row.waitlistPosition ? ` ${row.waitlistPosition}` : ''}
            </span>
            {OPEN_STATES.includes(row.state) && (
              <Button
                type="button"
                variant="outline"
                disabled={cancel.isPending}
                onClick={() => {
                  setFailed(false)
                  cancel.mutate(row.id, { onError: () => setFailed(true) })
                }}
                data-testid={BookingTestIds.ADMIN_CANCEL}
              >
                {copy.cancel}
              </Button>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}
