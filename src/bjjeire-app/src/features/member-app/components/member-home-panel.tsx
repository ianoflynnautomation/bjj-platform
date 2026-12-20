import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import type { BookingDto } from '@/types/booking'
import { formatDublinDateTime } from '@/utils/dublin-time'
import { useCheckInCode, useHomeBookings } from '../hooks/use-member-app'

const copy = uiContent.memberApp.home

function todayLabel(): string {
  return new Intl.DateTimeFormat('en-IE', {
    timeZone: 'Europe/Dublin',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(new Date())
}

function nextBooking(rows: BookingDto[] | undefined): BookingDto | null {
  const now = Date.now()
  const open = (rows ?? []).filter(row => {
    if (row.state !== 'booked' && row.state !== 'waitlisted') {
      return false
    }
    const time = new Date(row.startsAt).getTime()
    return !Number.isNaN(time) && time >= now
  })
  open.sort((left, right) => left.startsAt.localeCompare(right.startsAt))
  return open[0] ?? null
}

/** Today, the next booking, and the rotating check-in code (#9270). */
export const MemberHomePanel = function MemberHomePanel(): JSX.Element {
  const bookingOn = useFeatureFlag('Booking')
  const attendanceOn = useFeatureFlag('Attendance')
  const bookings = useHomeBookings(bookingOn)
  const code = useCheckInCode(attendanceOn)
  const next = nextBooking(bookings.data)

  return (
    <div className="space-y-6">
      <p
        className="text-sm text-fg-subtle"
        data-testid={GymTestIds.MEMBER_APP_TODAY}
      >
        {copy.today}. {todayLabel()}
      </p>
      {bookingOn && (
        <section className="space-y-2" aria-labelledby="member-app-next">
          <h2 id="member-app-next" className="text-lg font-semibold text-fg">
            {copy.nextHeading}
          </h2>
          {bookings.isPending ? <LoadingState /> : null}
          {bookings.isError ? (
            <ErrorState
              message={copy.loadFailed}
              onRetry={() => void bookings.refetch()}
            />
          ) : null}
          {bookings.isSuccess && next === null ? (
            <p className="text-sm text-fg-muted">{copy.noBooking}</p>
          ) : null}
          {bookings.isSuccess && next !== null ? (
            <p
              className="text-sm text-fg"
              data-testid={GymTestIds.MEMBER_APP_NEXT}
            >
              {next.className ?? copy.classFallback}.{' '}
              {formatDublinDateTime(next.startsAt)}
            </p>
          ) : null}
        </section>
      )}
      {attendanceOn && (
        <section className="space-y-2" aria-labelledby="member-app-code">
          <h2 id="member-app-code" className="text-lg font-semibold text-fg">
            {copy.codeHeading}
          </h2>
          {code.isPending ? <LoadingState /> : null}
          {code.isError ? (
            <p className="text-sm text-fg">{copy.codeUnavailable}</p>
          ) : null}
          {code.isSuccess ? (
            <p
              className="font-mono text-2xl font-semibold tracking-widest text-fg"
              data-testid={GymTestIds.MEMBER_APP_CHECK_IN}
            >
              {code.data.code}
            </p>
          ) : null}
        </section>
      )}
    </div>
  )
}
