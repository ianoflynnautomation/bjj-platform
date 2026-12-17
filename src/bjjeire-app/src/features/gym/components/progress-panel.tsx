import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import type { ProgressDto } from '@/types/belts'
import { useMyProgress } from '../hooks/useBelts'
import { checkLabel, formatDay, stepLabel } from '../utils/belt-format'

const copy = uiContent.gym.progress
const history = uiContent.gym.memberBelts

interface SystemProgressProps {
  progress: ProgressDto
}

const SystemProgress = function SystemProgress({
  progress,
}: SystemProgressProps): JSX.Element {
  const next = progress.next
  return (
    <article
      className="space-y-4 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={GymTestIds.PROGRESS_SYSTEM}
    >
      <p className="text-sm font-medium text-fg-muted">
        {progress.beltSystemName}
      </p>
      <h2 className="text-xl font-semibold text-fg">{stepLabel(progress)}</h2>
      <p className="text-sm text-fg-subtle">
        {copy.since(formatDay(progress.since))}
      </p>
      {next === null || next === undefined ? (
        <p className="text-sm text-fg">{copy.top}</p>
      ) : (
        <p className="text-sm text-fg">{copy.next(stepLabel(next))}</p>
      )}
      {next !== null && next !== undefined && !progress.requirementsSet && (
        <p className="text-sm text-fg-muted">{copy.noRequirements}</p>
      )}
      {progress.requirementsSet && progress.ready && (
        <p className="text-sm text-fg">{copy.ready}</p>
      )}
      {progress.missing.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-semibold text-fg">{copy.leftHeading}</h3>
          <ul aria-label={copy.leftHeading} className="space-y-1">
            {progress.missing.map(check => (
              <li
                key={`${check.requirement}:${check.curriculumItemId ?? ''}`}
                className="text-sm text-fg"
              >
                {checkLabel(check)}
              </li>
            ))}
          </ul>
        </div>
      )}
      {progress.met.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-semibold text-fg">{copy.metHeading}</h3>
          <ul aria-label={copy.metHeading} className="space-y-1">
            {progress.met.map(check => (
              <li
                key={`${check.requirement}:${check.curriculumItemId ?? ''}`}
                className="text-sm text-fg-muted"
              >
                {checkLabel(check)}
              </li>
            ))}
          </ul>
        </div>
      )}
      {progress.history.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-semibold text-fg">
            {copy.historyHeading}
          </h3>
          <ul aria-label={copy.historyHeading} className="space-y-1">
            {progress.history.map(promotion => (
              <li key={promotion.id} className="text-sm text-fg">
                {`${formatDay(promotion.on)}: ${stepLabel({
                  rankName: promotion.toRankName,
                  stripes: promotion.toStripes,
                })}, `}
                <span className="text-fg-muted">
                  {promotion.source === 'import' ||
                  typeof promotion.byName !== 'string'
                    ? history.imported
                    : history.recordedBy(promotion.byName)}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </article>
  )
}

/** The signed-in member's rank, history and what is left for the next step (#9233). */
export const ProgressPanel = function ProgressPanel(): JSX.Element {
  const progress = useMyProgress()
  const rows = progress.data ?? []

  return (
    <section className="space-y-6" data-testid={GymTestIds.PROGRESS}>
      {progress.isPending && <LoadingState message={copy.heading} />}
      {progress.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void progress.refetch()}
        />
      )}
      {progress.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {rows.map(row => (
        <SystemProgress key={row.beltSystemId} progress={row} />
      ))}
    </section>
  )
}
