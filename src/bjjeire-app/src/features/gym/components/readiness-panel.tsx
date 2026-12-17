import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import type { ReadinessDto } from '@/types/belts'
import { useReadiness, useRecordPromotion } from '../hooks/useBelts'
import {
  checkLabel,
  isPromotionExists,
  stepLabel,
  todayIso,
} from '../utils/belt-format'

const copy = uiContent.gym.readiness

function rowKey(row: ReadinessDto): string {
  return `${row.memberId}:${row.beltSystemId}`
}

/**
 * Members ready for their next stripe or belt at every location the staff
 * member reaches (#9231). Nothing is awarded until a coach confirms (#9232).
 */
export const ReadinessPanel = function ReadinessPanel(): JSX.Element {
  const readiness = useReadiness()
  const promote = useRecordPromotion()
  const [chosen, setChosen] = useState<ReadinessDto | null>(null)
  const [on, setOn] = useState(todayIso)
  const [recordedFor, setRecordedFor] = useState<string | null>(null)
  const [alreadyRecorded, setAlreadyRecorded] = useState(false)
  const rows = readiness.data ?? []

  function choose(row: ReadinessDto): void {
    promote.reset()
    setRecordedFor(null)
    setAlreadyRecorded(false)
    setOn(todayIso())
    setChosen(row)
  }

  function confirm(row: ReadinessDto): void {
    if (row.next === null || row.next === undefined) {
      return
    }
    promote.mutate(
      {
        memberId: row.memberId,
        beltSystemId: row.beltSystemId,
        toRank: row.next.rank,
        toStripes: row.next.stripes,
        locationId: row.locationId,
        on,
      },
      {
        onSuccess: () => {
          setRecordedFor(row.memberName)
          setChosen(null)
        },
        onError: error => {
          if (isPromotionExists(error)) {
            setAlreadyRecorded(true)
            setChosen(null)
          }
        },
      }
    )
  }

  return (
    <section className="space-y-8" data-testid={GymTestIds.READINESS}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {recordedFor !== null && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={GymTestIds.PROMOTION_RESULT}
        >
          {copy.recorded(recordedFor)}
        </p>
      )}
      {alreadyRecorded && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.alreadyRecorded}
        </p>
      )}
      {readiness.isPending && <LoadingState message={copy.heading} />}
      {readiness.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void readiness.refetch()}
        />
      )}
      {readiness.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {readiness.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-3">
          {rows.map(row => {
            const next =
              row.next === null || row.next === undefined
                ? ''
                : stepLabel(row.next)
            const open = chosen !== null && rowKey(chosen) === rowKey(row)
            return (
              <li
                key={rowKey(row)}
                data-testid={GymTestIds.READINESS_ROW}
                className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
              >
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <p className="font-semibold text-fg">{row.memberName}</p>
                  <p className="text-sm text-fg-muted">
                    {`${row.beltSystemName}: ${stepLabel(row)}`}
                  </p>
                </div>
                <ul aria-label={copy.met} className="space-y-1">
                  {row.met.map(check => (
                    <li
                      key={`${check.requirement}:${check.curriculumItemId ?? ''}`}
                      className="text-sm text-fg-muted"
                    >
                      {checkLabel(check)}
                    </li>
                  ))}
                </ul>
                {!open && next !== '' && (
                  <Button
                    type="button"
                    data-testid={GymTestIds.PROMOTE}
                    onClick={() => choose(row)}
                  >
                    {copy.promote(next)}
                  </Button>
                )}
                {open && (
                  <form
                    aria-label={copy.confirmHeading(row.memberName)}
                    data-testid={GymTestIds.PROMOTION_DIALOG}
                    className="space-y-3"
                    onSubmit={event => {
                      event.preventDefault()
                      confirm(row)
                    }}
                  >
                    <h2 className="text-base font-semibold text-fg">
                      {copy.confirmHeading(row.memberName)}
                    </h2>
                    <p className="text-sm text-fg">{next}</p>
                    <FormField
                      id={`promotion-${rowKey(row)}-on`}
                      label={copy.date}
                      type="date"
                      value={on}
                      onChange={setOn}
                    />
                    {promote.isError && !isPromotionExists(promote.error) && (
                      <p
                        role="alert"
                        className="text-sm text-danger-600 dark:text-danger-400"
                      >
                        {copy.failed}
                      </p>
                    )}
                    <div className="flex gap-2">
                      <Button
                        type="submit"
                        disabled={promote.isPending}
                        data-testid={GymTestIds.PROMOTION_CONFIRM}
                      >
                        {promote.isPending ? copy.recording : copy.confirm}
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        onClick={() => setChosen(null)}
                      >
                        {copy.cancel}
                      </Button>
                    </div>
                  </form>
                )}
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
