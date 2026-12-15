import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { useAccessLog } from '../hooks/use-access-log'

const copy = uiContent.kiosk.accessLog
const reasons = uiContent.kiosk.reasons

export const AccessLogPanel = function AccessLogPanel(): JSX.Element {
  const log = useAccessLog()
  const rows = log.data?.data ?? []

  return (
    <section className="space-y-6" data-testid={KioskTestIds.ACCESS_LOG}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {log.isPending && <LoadingState message={copy.heading} />}
      {log.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void log.refetch()}
        />
      )}
      {log.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {log.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-2">
          {rows.map(row => (
            <li
              key={row.id}
              className="text-sm text-fg"
              data-testid={KioskTestIds.ACCESS_ROW}
            >
              <span className="font-semibold">
                {row.memberName ?? row.checkInPointName}
              </span>
              <span className="text-fg-muted">
                {' '}
                {outcomeLabel(row.outcome)}
                {row.reason ? ` (${reasonLabel(row.reason)})` : ''}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

function outcomeLabel(outcome: string): string {
  if (outcome === 'allowed') {
    return copy.outcomes.allowed
  }
  if (outcome === 'refused') {
    return copy.outcomes.refused
  }
  if (outcome === 'overridden') {
    return copy.outcomes.overridden
  }
  return outcome
}

function reasonLabel(reason: string): string {
  if (reason === 'notCovered') {
    return reasons.notCovered
  }
  if (reason === 'outsideHours') {
    return reasons.outsideHours
  }
  if (reason === 'pastDue') {
    return reasons.pastDue
  }
  if (reason === 'frozen') {
    return reasons.frozen
  }
  if (reason === 'cancelled') {
    return reasons.cancelled
  }
  if (reason === 'unknownCode') {
    return reasons.unknownCode
  }
  return reason
}
