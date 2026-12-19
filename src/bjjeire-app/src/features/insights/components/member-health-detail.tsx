import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { logger } from '@/lib/logger'
import type { MemberHealthDto } from '@/types/insights'
import { useMemberHealth } from '../hooks/useMemberInsights'
import { fill } from '../utils/dashboard-format'
import { longDate } from '../utils/forecast-format'
import { labelText, reasonText } from '../utils/member-insights-format'

const copy = uiContent.insights.memberInsights.detail

type CopyState = 'idle' | 'copied' | 'failed'

interface DraftProps {
  text: string
}

/** The drafted message. Nothing is sent from here: staff copy it and send it themselves (umbrella FR-074, #9321). */
const Draft = function Draft({ text }: DraftProps): JSX.Element {
  const [state, setState] = useState<CopyState>('idle')

  async function handleCopy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(text)
      setState('copied')
    } catch (error) {
      logger.warn('The drafted message could not be copied', error)
      setState('failed')
    }
  }

  return (
    <div className="space-y-2">
      <h3 className="text-sm font-semibold text-fg">{copy.draftHeading}</h3>
      <label
        className="block text-sm font-medium text-fg"
        htmlFor="member-health-draft"
      >
        {copy.draftLabel}
        <textarea
          id="member-health-draft"
          readOnly
          rows={7}
          value={text}
          className="mt-1 block w-full rounded-lg bg-surface-solid px-3 py-2 text-sm text-fg ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
        />
      </label>
      <p className="text-sm text-fg-subtle">{copy.draftNote}</p>
      <div className="flex flex-wrap items-center gap-3">
        <Button variant="outline" size="sm" onClick={() => void handleCopy()}>
          {copy.copy}
        </Button>
        <p role="status" className="text-sm text-fg-muted">
          {state === 'copied' && copy.copied}
          {state === 'failed' && copy.copyFailed}
        </p>
      </div>
    </div>
  )
}

interface HealthBodyProps {
  health: MemberHealthDto
}

const HealthBody = function HealthBody({
  health,
}: HealthBodyProps): JSX.Element {
  if (health.optedOut || health.label === null || health.label === undefined) {
    return <p className="text-sm text-fg">{copy.optedOut}</p>
  }
  return (
    <div className="space-y-4">
      <p className="text-sm font-medium text-fg">{labelText(health.label)}</p>
      <div className="space-y-1">
        <h3 className="text-sm font-semibold text-fg">{copy.reasonsHeading}</h3>
        <ul className="list-disc space-y-1 pl-5 text-sm text-fg">
          {health.reasons.map(reason => (
            <li key={reason.code}>{reasonText(reason)}</li>
          ))}
        </ul>
      </div>
      {health.history.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-semibold text-fg">
            {copy.historyHeading}
          </h3>
          <ol className="space-y-1 text-sm text-fg-muted">
            {health.history.map(entry => (
              <li key={entry.on}>
                {fill(copy.historyEntry, {
                  label: labelText(entry.label),
                  date: longDate(entry.on),
                })}
              </li>
            ))}
          </ol>
        </div>
      )}
      {health.draft !== null && health.draft !== undefined && (
        <Draft text={health.draft.text} />
      )}
    </div>
  )
}

interface MemberHealthDetailProps {
  memberId: string
  onClose: () => void
  dataTestId?: string
}

/** One member's health view: label, reasons, the last 26 weeks and, when drifting, a drafted message (#9321). */
export const MemberHealthDetail = function MemberHealthDetail({
  memberId,
  onClose,
  dataTestId,
}: MemberHealthDetailProps): JSX.Element {
  const health = useMemberHealth(memberId)
  return (
    <section
      className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      aria-labelledby="member-health-heading"
      data-testid={dataTestId}
    >
      <div className="flex flex-wrap items-baseline justify-between gap-3">
        <h2
          id="member-health-heading"
          className="text-lg font-semibold text-fg"
        >
          {health.data?.name ?? ''}
        </h2>
        <Button variant="outline" size="sm" onClick={onClose}>
          {copy.close}
        </Button>
      </div>
      {health.isPending && <LoadingState />}
      {health.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void health.refetch()}
        />
      )}
      {health.data !== undefined && <HealthBody health={health.data} />}
    </section>
  )
}
