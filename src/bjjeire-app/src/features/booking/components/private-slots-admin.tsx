import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import { formatAmount } from '@/features/billing/utils/billing-format'
import { dublinLocalToIso, formatDublinDateTime } from '@/utils/dublin-time'
import {
  useCreatePrivateSlot,
  useDeletePrivateSlot,
  usePrivateSlots,
} from '../hooks/useBooking'

const copy = uiContent.booking.admin

interface PrivateSlotsAdminProps {
  locationId: string
  /** The signed-in staff member, who offers the time. */
  coachId: string
}

/** Private-lesson times at one location: offer one, remove an open one (#9243). */
export const PrivateSlotsAdmin = function PrivateSlotsAdmin({
  locationId,
  coachId,
}: PrivateSlotsAdminProps): JSX.Element {
  const slots = usePrivateSlots(locationId)
  const create = useCreatePrivateSlot()
  const remove = useDeletePrivateSlot()
  const [startsAt, setStartsAt] = useState('')
  const [duration, setDuration] = useState('60')
  const [price, setPrice] = useState('0')
  const [message, setMessage] = useState<string | null>(null)

  function submit(): void {
    const iso = dublinLocalToIso(startsAt)
    const minutes = Number(duration)
    const cents = Number(price)
    if (
      iso === null ||
      new Date(iso).getTime() <= Date.now() ||
      !Number.isInteger(minutes) ||
      minutes < 15 ||
      minutes > 480 ||
      !Number.isInteger(cents) ||
      cents < 0
    ) {
      setMessage(copy.slotInvalid)
      return
    }
    setMessage(null)
    create.mutate(
      {
        locationId,
        coachId,
        startsAt: iso,
        durationMinutes: minutes,
        price: cents,
      },
      {
        onSuccess: () => setStartsAt(''),
        onError: () => setMessage(copy.slotFailed),
      }
    )
  }

  const rows = slots.data ?? []
  return (
    <div className="space-y-3">
      <h2 className="text-lg font-semibold text-fg">{copy.slotsHeading}</h2>
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      {slots.isPending && <LoadingState message={copy.slotsHeading} />}
      {slots.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void slots.refetch()}
        />
      )}
      {!slots.isPending && !slots.isError && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.noSlots}</p>
      )}
      <ul aria-label={copy.slotsLabel} className="space-y-2">
        {rows.map(slot => (
          <li
            key={slot.id}
            data-testid={BookingTestIds.ADMIN_SLOT_ROW}
            className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border p-3"
          >
            <span className="text-sm text-fg">
              {formatDublinDateTime(slot.startsAt)}
              {' · '}
              {slot.coachName}
              {' · '}
              {formatAmount(slot.price, slot.currency)}
              {' · '}
              {slot.state === 'booked' ? copy.slotBooked : copy.slotOpen}
            </span>
            {slot.state === 'open' && (
              <Button
                type="button"
                variant="outline"
                disabled={remove.isPending}
                onClick={() =>
                  remove.mutate(slot.id, {
                    onError: () => setMessage(copy.slotFailed),
                  })
                }
                data-testid={BookingTestIds.SLOT_REMOVE}
              >
                {copy.slotRemove}
              </Button>
            )}
          </li>
        ))}
      </ul>
      <div className="grid gap-4 sm:grid-cols-3">
        <FormField
          id="booking-slot-starts"
          label={copy.slotStartsAt}
          type="datetime-local"
          value={startsAt}
          onChange={setStartsAt}
        />
        <FormField
          id="booking-slot-duration"
          label={copy.slotDuration}
          inputMode="numeric"
          value={duration}
          onChange={setDuration}
        />
        <FormField
          id="booking-slot-price"
          label={copy.slotPrice}
          inputMode="numeric"
          value={price}
          onChange={setPrice}
        />
      </div>
      <Button
        type="button"
        onClick={submit}
        disabled={create.isPending}
        data-testid={BookingTestIds.SLOT_ADD}
      >
        {create.isPending ? copy.slotAdding : copy.slotAdd}
      </Button>
    </div>
  )
}
