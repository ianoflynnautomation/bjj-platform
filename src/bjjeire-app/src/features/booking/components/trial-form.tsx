import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import type { TrialResultDto } from '@/types/booking'
import { formatDublinDateTime } from '@/utils/dublin-time'
import {
  useBookableSessions,
  useBookingLocations,
  useBookTrial,
} from '../hooks/useBooking'
import { fill, problemType } from '../utils/booking-format'

const copy = uiContent.booking.trial
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/u

/** A visitor books a trial class with a name and an email (#9244). No sign-in. */
export const TrialForm = function TrialForm(): JSX.Element {
  const locations = useBookingLocations()
  const sessions = useBookableSessions(locations.ids)
  const trial = useBookTrial()
  const [sessionId, setSessionId] = useState('')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [done, setDone] = useState<TrialResultDto | null>(null)

  function submit(): void {
    if (sessionId === '' || name.trim() === '' || !EMAIL.test(email.trim())) {
      setMessage(copy.invalid)
      return
    }
    setMessage(null)
    trial.mutate(
      { sessionId, name: name.trim(), email: email.trim() },
      {
        onSuccess: setDone,
        onError: error =>
          setMessage(copy.errors[problemType(error) ?? ''] ?? copy.failed),
      }
    )
  }

  if (done !== null) {
    return (
      <p
        role="status"
        className="text-fg"
        data-testid={BookingTestIds.TRIAL_DONE}
      >
        {fill(copy.done, {
          className: done.className,
          when: formatDublinDateTime(done.startsAt),
        })}
      </p>
    )
  }
  if (locations.isPending || (locations.ids.length > 0 && sessions.isPending)) {
    return <LoadingState message={copy.loading} />
  }
  if (sessions.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void sessions.refetch()}
      />
    )
  }
  const open = (sessions.data ?? []).filter(session => session.placesLeft !== 0)
  if (open.length === 0) {
    return <p className="text-sm text-fg-muted">{copy.noSessions}</p>
  }

  return (
    <form
      className="space-y-6"
      data-testid={BookingTestIds.TRIAL_FORM}
      noValidate
      onSubmit={event => {
        event.preventDefault()
        submit()
      }}
    >
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      <fieldset className="space-y-2">
        <legend className="text-sm font-semibold text-fg-muted">
          {copy.sessionsLegend}
        </legend>
        {open.map(session => (
          <label
            key={session.sessionId}
            className="flex items-center gap-2 text-sm text-fg"
          >
            <input
              type="radio"
              name="trial-session"
              value={session.sessionId}
              checked={sessionId === session.sessionId}
              onChange={() => setSessionId(session.sessionId)}
            />
            {session.className} · {formatDublinDateTime(session.startsAt)}
          </label>
        ))}
      </fieldset>
      <FormField
        id="trial-name"
        label={copy.name}
        value={name}
        onChange={setName}
      />
      <FormField
        id="trial-email"
        label={copy.email}
        type="email"
        value={email}
        onChange={setEmail}
      />
      <Button
        type="submit"
        disabled={trial.isPending}
        data-testid={BookingTestIds.TRIAL_SUBMIT}
      >
        {trial.isPending ? copy.submitting : copy.submit}
      </Button>
    </form>
  )
}
