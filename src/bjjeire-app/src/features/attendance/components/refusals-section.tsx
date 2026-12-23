import { useState, type JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { useRefusals } from '../hooks/use-attendance'
import { RefusalRow } from './refusal-row'

const copy = uiContent.kiosk.attendance.refusals

/** Members refused at the tablet, for staff to let in with a reason (#9221). */
export const RefusalsSection = function RefusalsSection(): JSX.Element | null {
  const refusals = useRefusals()
  const [letIn, setLetIn] = useState<string | null>(null)
  const rows = refusals.data ?? []

  if (refusals.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void refusals.refetch()}
      />
    )
  }
  if (rows.length === 0 && letIn === null) {
    return null
  }
  return (
    <section className="space-y-3" data-testid={KioskTestIds.REFUSALS}>
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {letIn !== null && (
        <p role="status" className="text-sm text-fg">
          {copy.done(letIn)}
        </p>
      )}
      {rows.length > 0 && (
        <ul aria-label={copy.heading} className="space-y-3">
          {rows.map(row => (
            <RefusalRow key={row.id} refusal={row} onLetIn={setLetIn} />
          ))}
        </ul>
      )}
    </section>
  )
}
