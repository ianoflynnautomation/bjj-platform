import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { enqueueCheckIn, newOpId } from '@/lib/kiosk-device'
import { decideOffline } from '../kiosk-access'
import { checkIn } from '../api/kiosk-api'
import { useKioskDesk } from '../hooks/use-kiosk-desk'

const copy = uiContent.kiosk

export const KioskCheckIn = function KioskCheckIn(): JSX.Element {
  const desk = useKioskDesk(true)
  const [code, setCode] = useState('')
  const [sessionId, setSessionId] = useState('')
  const [notice, setNotice] = useState<string | null>(null)
  const [refusal, setRefusal] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const sessions = (desk.rules?.sessions ?? []).map(session => ({
    value: session.id,
    label: session.name,
  }))

  async function submit(): Promise<void> {
    const trimmed = code.trim()
    if (trimmed === '' || busy) {
      return
    }
    setBusy(true)
    setNotice(null)
    setRefusal(null)
    const at = new Date().toISOString()
    const opId = newOpId()
    const session = sessionId === '' ? undefined : sessionId
    try {
      if (!desk.online) {
        const decision = decideOffline(desk.rules, trimmed, session, at)
        if (decision.outcome !== 'allowed') {
          setRefusal(reasonText(decision.reason))
          return
        }
        await enqueueCheckIn({ opId, code: trimmed, sessionId: session, at })
        setNotice(copy.queued)
        return
      }
      const result = await checkIn({
        code: trimmed,
        sessionId: session,
        opId,
        at,
      })
      if (result.outcome === 'allowed' || result.outcome === 'overridden') {
        setNotice(result.memberName ?? copy.allowed)
      } else {
        setRefusal(reasonText(result.reason))
      }
    } catch {
      setRefusal(copy.loadFailed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section
      className="mx-auto max-w-lg space-y-6 px-4 py-8"
      data-testid={KioskTestIds.ROOT}
    >
      <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
      {!desk.online && (
        <p
          role="status"
          className="rounded-lg bg-surface-sunken px-3 py-2 text-sm text-fg"
          data-testid={KioskTestIds.OFFLINE}
        >
          {copy.offline}
        </p>
      )}
      {desk.failed && desk.rules === null && (
        <ErrorState message={copy.loadFailed} onRetry={desk.reload} />
      )}
      {desk.rules === null && !desk.failed && (
        <LoadingState message={copy.heading} />
      )}
      {desk.rules !== null && (
        <form
          className="space-y-4"
          data-testid={KioskTestIds.READY}
          onSubmit={event => {
            event.preventDefault()
            void submit()
          }}
        >
          <FormField
            id="kiosk-code"
            label={copy.code}
            value={code}
            onChange={setCode}
          />
          <SelectField
            id="kiosk-session"
            label={copy.session}
            value={sessionId}
            onChange={setSessionId}
            options={sessions}
            placeholder={copy.sessionNone}
          />
          {notice !== null && (
            <p
              role="status"
              className="text-sm text-fg"
              data-testid={KioskTestIds.RESULT}
            >
              {notice}
            </p>
          )}
          {refusal !== null && (
            <p
              role="alert"
              className="text-sm text-danger-600 dark:text-danger-400"
              data-testid={KioskTestIds.REFUSAL}
            >
              {refusal}
            </p>
          )}
          <Button
            type="submit"
            disabled={busy}
            data-testid={KioskTestIds.SUBMIT}
          >
            {busy ? copy.checkingIn : copy.submit}
          </Button>
        </form>
      )}
    </section>
  )
}

function reasonText(reason: string | null | undefined): string {
  if (reason === 'notCovered') {
    return copy.reasons.notCovered
  }
  if (reason === 'outsideHours') {
    return copy.reasons.outsideHours
  }
  if (reason === 'pastDue') {
    return copy.reasons.pastDue
  }
  if (reason === 'frozen') {
    return copy.reasons.frozen
  }
  if (reason === 'cancelled') {
    return copy.reasons.cancelled
  }
  return copy.reasons.unknownCode
}
