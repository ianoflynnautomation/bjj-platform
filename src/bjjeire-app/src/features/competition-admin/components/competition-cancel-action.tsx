import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { CompetitionAdminCancelTestIds } from '@/constants/competitionDataTestIds'
import type { CompetitionDto } from '@/types/competitions'
import { cancelCompetition } from '../api/competition-admin-api'
import {
  ADMIN_COMPETITIONS_KEY,
  adminRegistrationsKey,
} from '../api/query-keys'
import { problemMessage } from '../utils/problem-message'

const copy = uiContent.competitionAdmin.cancelCompetition

interface CompetitionCancelActionProps {
  competition: CompetitionDto
  /** A cancelled competition with a refund Stripe refused: offer to try the refunds again. */
  hasFailedRefunds: boolean
}

/** Cancels the competition, refunding every confirmed sign-up, after a warning (#5026). */
export const CompetitionCancelAction = function CompetitionCancelAction({
  competition,
  hasFailedRefunds,
}: CompetitionCancelActionProps): JSX.Element | null {
  const queryClient = useQueryClient()
  const [confirming, setConfirming] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const cancel = useMutation({
    mutationFn: () => cancelCompetition(competition.id),
    onSuccess: saved => {
      queryClient.setQueryData(['admin-competition', saved.id], saved)
      void queryClient.invalidateQueries({
        queryKey: ADMIN_COMPETITIONS_KEY,
      })
      void queryClient.invalidateQueries({
        queryKey: adminRegistrationsKey(saved.id),
      })
      setConfirming(false)
      setNotice(
        competition.status === 'CANCELLED' ? copy.retried : copy.cancelled
      )
    },
    onError: failure => setError(problemMessage(failure)),
  })

  const cancellable =
    competition.status === 'DRAFT' || competition.status === 'PUBLISHED'
  const retryable = competition.status === 'CANCELLED' && hasFailedRefunds

  function run(): void {
    setError(null)
    setNotice(null)
    cancel.mutate()
  }

  return (
    <div className="space-y-3">
      {cancellable && !confirming && (
        <Button
          type="button"
          variant="outline"
          onClick={() => {
            setError(null)
            setConfirming(true)
          }}
          data-testid={CompetitionAdminCancelTestIds.BUTTON}
        >
          {copy.button}
        </Button>
      )}
      {retryable && (
        <Button
          type="button"
          variant="outline"
          disabled={cancel.isPending}
          onClick={run}
          data-testid={CompetitionAdminCancelTestIds.RETRY}
        >
          {copy.retry}
        </Button>
      )}
      {cancellable && confirming && (
        <div
          role="alertdialog"
          aria-labelledby="competition-cancel-warning"
          className="space-y-3 rounded-lg p-4 ring-1 ring-danger-500"
        >
          <p
            id="competition-cancel-warning"
            className="text-sm text-fg"
            data-testid={CompetitionAdminCancelTestIds.WARNING}
          >
            {copy.warning}
          </p>
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              disabled={cancel.isPending}
              onClick={run}
              className="bg-danger-600 hover:bg-danger-700 dark:bg-danger-600 dark:hover:bg-danger-700"
              data-testid={CompetitionAdminCancelTestIds.CONFIRM}
            >
              {cancel.isPending ? copy.cancelling : copy.confirm}
            </Button>
            <Button
              type="button"
              variant="outline"
              disabled={cancel.isPending}
              onClick={() => setConfirming(false)}
              data-testid={CompetitionAdminCancelTestIds.KEEP}
            >
              {copy.keep}
            </Button>
          </div>
        </div>
      )}
      {notice && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={CompetitionAdminCancelTestIds.NOTICE}
        >
          {notice}
        </p>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={CompetitionAdminCancelTestIds.ERROR}
        >
          {error}
        </p>
      )}
    </div>
  )
}
