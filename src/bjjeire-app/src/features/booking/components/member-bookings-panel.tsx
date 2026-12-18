import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import { formatAmount } from '@/features/billing/utils/billing-format'
import type {
  BookingDto,
  PrivateSlotDto,
  TrialSessionDto,
} from '@/types/booking'
import { formatDublinDateTime } from '@/utils/dublin-time'
import {
  useBook,
  useBookableSessions,
  useBookingLocations,
  useBookPrivateSlot,
  useCancelMyBooking,
  useMemberRules,
  useMyBookings,
  useOpenSlots,
} from '../hooks/useBooking'
import { fill, offersWaitlist, problemType } from '../utils/booking-format'

const copy = uiContent.booking.mine
const OPEN_STATES = ['booked', 'waitlisted']

interface Notice {
  kind: 'status' | 'alert'
  text: string
}

/** A member books classes, joins a waitlist, cancels, and books private lessons (#9240 to #9243). */
export const MemberBookingsPanel = function MemberBookingsPanel(): JSX.Element {
  const locations = useBookingLocations()
  const sessions = useBookableSessions(locations.ids)
  const rules = useMemberRules(locations.ids)
  const slots = useOpenSlots(locations.ids)
  const mine = useMyBookings()
  const book = useBook()
  const cancel = useCancelMyBooking()
  const bookSlot = useBookPrivateSlot()
  const [notice, setNotice] = useState<Notice | null>(null)
  const [waitlistFor, setWaitlistFor] = useState<string | null>(null)

  function refusal(error: unknown): string {
    return copy.errors[problemType(error) ?? ''] ?? copy.failed
  }

  function bookSession(session: TrialSessionDto, waitlist: boolean): void {
    setNotice(null)
    book.mutate(
      { sessionId: session.sessionId, waitlist },
      {
        onSuccess: booking => {
          setWaitlistFor(null)
          setNotice({
            kind: 'status',
            text:
              booking.state === 'waitlisted'
                ? fill(copy.waitlisted, {
                    position: String(booking.waitlistPosition ?? 1),
                  })
                : fill(copy.booked, { rule: booking.rule ?? '' }),
          })
        },
        onError: error => {
          if (offersWaitlist(error)) {
            setWaitlistFor(session.sessionId)
            setNotice({
              kind: 'alert',
              text: fill(copy.fullMessage, { className: session.className }),
            })
            return
          }
          setNotice({ kind: 'alert', text: refusal(error) })
        },
      }
    )
  }

  function cancelBooking(booking: BookingDto): void {
    setNotice(null)
    cancel.mutate(booking.id, {
      onSuccess: cancelled =>
        setNotice({
          kind: 'status',
          text:
            cancelled.state === 'lateCancelled'
              ? copy.lateCancelled
              : copy.cancelled,
        }),
      onError: error => setNotice({ kind: 'alert', text: refusal(error) }),
    })
  }

  function bookPrivate(slot: PrivateSlotDto): void {
    setNotice(null)
    bookSlot.mutate(slot.id, {
      onSuccess: () => setNotice({ kind: 'status', text: copy.privateBooked }),
      onError: error => setNotice({ kind: 'alert', text: refusal(error) }),
    })
  }

  const pending =
    locations.isPending ||
    mine.isPending ||
    (locations.ids.length > 0 && sessions.isPending)
  if (pending) {
    return <LoadingState message={copy.loading} />
  }
  if (mine.isError || sessions.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => {
          void mine.refetch()
          void sessions.refetch()
        }}
      />
    )
  }
  const sessionRows = sessions.data ?? []
  const bookingRows = mine.data ?? []
  const slotRows = slots.data ?? []
  const busy = book.isPending || cancel.isPending || bookSlot.isPending

  return (
    <section className="space-y-8" data-testid={BookingTestIds.MINE}>
      {notice !== null && (
        <p
          role={notice.kind}
          className={
            notice.kind === 'alert'
              ? 'text-sm text-danger-600 dark:text-danger-400'
              : 'text-sm text-fg'
          }
        >
          {notice.text}
        </p>
      )}

      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-fg">
          {copy.sessionsHeading}
        </h2>
        {sessionRows.length === 0 && (
          <p className="text-sm text-fg-muted">{copy.noSessions}</p>
        )}
        <ul aria-label={copy.sessionsLabel} className="space-y-3">
          {sessionRows.map(session => {
            const full = session.placesLeft === 0
            const rule = rules.data?.[session.locationId]?.description
            return (
              <li
                key={session.sessionId}
                data-testid={BookingTestIds.SESSION_ROW}
                className="space-y-2 rounded-lg border border-border p-4"
              >
                <p className="font-semibold text-fg">{session.className}</p>
                <p className="text-sm text-fg-subtle">
                  {formatDublinDateTime(session.startsAt)}
                  {' · '}
                  {full
                    ? copy.full
                    : session.placesLeft !== undefined &&
                        session.placesLeft !== null
                      ? fill(copy.placesLeft, {
                          count: String(session.placesLeft),
                        })
                      : null}
                </p>
                {rule !== undefined && (
                  <p className="text-sm text-fg-muted">{rule}</p>
                )}
                {waitlistFor === session.sessionId || full ? (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={busy}
                    onClick={() => bookSession(session, true)}
                    data-testid={BookingTestIds.JOIN_WAITLIST}
                  >
                    {copy.joinWaitlist}
                  </Button>
                ) : (
                  <Button
                    type="button"
                    disabled={busy}
                    onClick={() => bookSession(session, false)}
                    data-testid={BookingTestIds.BOOK}
                  >
                    {book.isPending ? copy.booking : copy.book}
                  </Button>
                )}
              </li>
            )
          })}
        </ul>
      </div>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-fg">{copy.mineHeading}</h2>
        {bookingRows.length === 0 && (
          <p className="text-sm text-fg-muted">{copy.noBookings}</p>
        )}
        <ul aria-label={copy.mineLabel} className="space-y-3">
          {bookingRows.map(booking => (
            <li
              key={booking.id}
              data-testid={BookingTestIds.MY_BOOKING}
              className="space-y-1 rounded-lg border border-border p-4"
            >
              <p className="font-semibold text-fg">
                {booking.className}
                {booking.memberName ? ` · ${booking.memberName}` : ''}
              </p>
              <p className="text-sm text-fg-subtle">
                {formatDublinDateTime(booking.startsAt)}
                {' · '}
                {copy.states[booking.state] ?? booking.state}
              </p>
              {booking.state === 'waitlisted' &&
                booking.waitlistPosition !== undefined &&
                booking.waitlistPosition !== null && (
                  <p className="text-sm text-fg-muted">
                    {fill(copy.waitlistPosition, {
                      position: String(booking.waitlistPosition),
                    })}
                  </p>
                )}
              {booking.fee !== undefined &&
                booking.fee !== null &&
                booking.fee > 0 && (
                  <p className="text-sm text-fg-muted">
                    {fill(copy.fee, {
                      amount: formatAmount(booking.fee, booking.currency),
                    })}
                  </p>
                )}
              {booking.payment && (
                <p className="text-sm text-fg-muted">
                  {copy.payment[booking.payment]}
                </p>
              )}
              {OPEN_STATES.includes(booking.state) &&
                !booking.privateSlotId && (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={busy}
                    onClick={() => cancelBooking(booking)}
                    data-testid={BookingTestIds.CANCEL}
                  >
                    {cancel.isPending ? copy.cancelling : copy.cancel}
                  </Button>
                )}
            </li>
          ))}
        </ul>
      </div>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-fg">{copy.privateHeading}</h2>
        {slotRows.length === 0 && (
          <p className="text-sm text-fg-muted">{copy.noSlots}</p>
        )}
        <ul aria-label={copy.privateLabel} className="space-y-3">
          {slotRows.map(slot => (
            <li
              key={slot.id}
              data-testid={BookingTestIds.SLOT_ROW}
              className="space-y-2 rounded-lg border border-border p-4"
            >
              <p className="font-semibold text-fg">
                {fill(copy.withCoach, { coach: slot.coachName ?? '' })}
              </p>
              <p className="text-sm text-fg-subtle">
                {formatDublinDateTime(slot.startsAt)}
                {' · '}
                {slot.price > 0
                  ? formatAmount(slot.price, slot.currency)
                  : copy.free}
              </p>
              <Button
                type="button"
                disabled={busy}
                onClick={() => bookPrivate(slot)}
                data-testid={BookingTestIds.BOOK_SLOT}
              >
                {copy.bookPrivate}
              </Button>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
