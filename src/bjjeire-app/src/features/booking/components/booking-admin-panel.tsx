import { useState, type JSX } from 'react'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { formatDublinDateTime } from '@/utils/dublin-time'
import { useBookableSessions, useBookingLocations } from '../hooks/useBooking'
import { BookingRulesForm } from './booking-rules-form'
import { ClassList } from './class-list'
import { PrivateSlotsAdmin } from './private-slots-admin'

const copy = uiContent.booking.admin

/** Class lists (#9241), cancellation rules (#9242) and private-lesson times (#9243), each for the roles that may use it. */
export const BookingAdminPanel = function BookingAdminPanel(): JSX.Element {
  const staff = useStaff()
  const bookingLocations = useBookingLocations()
  const reach = staff?.locationIds ?? []
  const locationIds = bookingLocations.ids.filter(
    id => reach.length === 0 || reach.includes(id)
  )
  const names = useLocations(mayUse(staff, 'locations'))
  const nameOf = (id: string): string =>
    names.data?.data.find(location => location.id === id)?.name ?? id
  const [chosenLocation, setChosenLocation] = useState('')
  const locationId = locationIds.includes(chosenLocation)
    ? chosenLocation
    : (locationIds[0] ?? '')
  const sessions = useBookableSessions(
    mayUse(staff, 'bookingClassList') && locationId !== '' ? [locationId] : []
  )
  const [chosenSession, setChosenSession] = useState('')
  const sessionRows = sessions.data ?? []
  const sessionId = sessionRows.some(row => row.sessionId === chosenSession)
    ? chosenSession
    : (sessionRows[0]?.sessionId ?? null)

  return (
    <section className="space-y-8" data-testid={BookingTestIds.ADMIN}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {locationIds.length > 1 && (
        <SelectField
          id="booking-admin-location"
          label={copy.location}
          value={locationId}
          onChange={setChosenLocation}
          options={locationIds.map(id => ({ value: id, label: nameOf(id) }))}
          placeholder={copy.locationPlaceholder}
        />
      )}
      {locationId !== '' && mayUse(staff, 'bookingClassList') && (
        <div className="space-y-3">
          <h2 className="text-lg font-semibold text-fg">
            {copy.classListHeading}
          </h2>
          {!sessions.isPending && sessionRows.length === 0 && (
            <p className="text-sm text-fg-muted">{copy.noSessions}</p>
          )}
          {sessionRows.length > 0 && (
            <SelectField
              id="booking-admin-session"
              label={copy.session}
              value={sessionId ?? ''}
              onChange={setChosenSession}
              options={sessionRows.map(row => ({
                value: row.sessionId,
                label: `${row.className} · ${formatDublinDateTime(row.startsAt)}`,
              }))}
              placeholder={copy.sessionPlaceholder}
            />
          )}
          {sessionId !== null && <ClassList sessionId={sessionId} />}
        </div>
      )}
      {locationId !== '' && mayUse(staff, 'bookingRules') && (
        <BookingRulesForm key={locationId} locationId={locationId} />
      )}
      {locationId !== '' && staff !== null && mayUse(staff, 'privateSlots') && (
        <PrivateSlotsAdmin locationId={locationId} coachId={staff.id} />
      )}
    </section>
  )
}
