import { BackLink } from '@/components/ui/link/back-link'
import { useState, type JSX } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { Link, useParams } from 'react-router'
import { Badge } from '@/components/ui/badge/badge'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { CompetitionAdminTestIds } from '@/constants/competitionDataTestIds'
import {
  getAdminCompetition,
  publishCompetition,
  updateCompetition,
} from '@/features/competition-admin/api/competition-admin-api'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { AdminSignUps } from '@/features/competition-admin/components/admin-sign-ups'
import { CompetitionCancelAction } from '@/features/competition-admin/components/competition-cancel-action'
import { CompetitionFinishAction } from '@/features/competition-admin/components/competition-finish-action'
import { DivisionResults } from '@/features/competition-admin/components/division-results'
import { useAdminRegistrations } from '@/features/competition-admin/hooks/useAdminRegistrations'
import { ADMIN_COMPETITIONS_KEY } from '@/features/competition-admin/api/query-keys'
import { CompetitionForm } from '@/features/competition-admin/components/competition-form'
import { problemMessage } from '@/features/competition-admin/utils/problem-message'
import { toFormValues } from '@/features/competition-admin/utils/competition-form'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import type { CompetitionCommand, CompetitionDto } from '@/types/competitions'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { refusedForLocation } from '@/features/staff/utils/refusal'

const copy = uiContent.competitionAdmin
const { statuses } = uiContent.competition

interface EditorProps {
  competition: CompetitionDto
}

const CompetitionEditor = function CompetitionEditor({
  competition,
}: EditorProps): JSX.Element {
  const queryClient = useQueryClient()
  const [dirty, setDirty] = useState(false)
  // Remounts the form with the server's copy after each save, so new divisions carry their ids.
  const [revision, setRevision] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  // A coach views the competition, its results and sign-ups; only owner and manager change it (#9103).
  const manage = mayUse(useStaff(), 'competitionsManage')

  function stored(saved: CompetitionDto, message: string): void {
    queryClient.setQueryData(['admin-competition', saved.id], saved)
    void queryClient.invalidateQueries({
      queryKey: ADMIN_COMPETITIONS_KEY,
    })
    setDirty(false)
    setRevision(current => current + 1)
    setNotice(message)
  }

  const save = useMutation({
    // The version this copy was loaded at: a save from a stale tab is refused, not merged.
    mutationFn: (command: CompetitionCommand) =>
      updateCompetition(competition.id, {
        ...command,
        version: competition.version,
      }),
    onSuccess: saved => stored(saved, copy.edit.saved),
    onError: failure => setError(problemMessage(failure)),
  })
  const publish = useMutation({
    mutationFn: () => publishCompetition(competition.id),
    onSuccess: published => stored(published, copy.publish.published),
    onError: failure => setError(problemMessage(failure)),
  })

  const readOnly =
    competition.status === 'CANCELLED' || competition.status === 'FINISHED'
  // Shares the sign-up list's cache: a refund Stripe refused can be retried from here.
  const registrations = useAdminRegistrations(competition.id)
  const hasFailedRefunds = (registrations.data ?? []).some(
    row => row.refundStatus === 'FAILED'
  )
  let publishHint: string | null = null
  if (dirty) {
    publishHint = copy.publish.unsavedChanges
  } else if (competition.divisions.length === 0) {
    publishHint = copy.publish.needsDivisions
  }

  const publishAction =
    competition.status === 'DRAFT' ? (
      <div className="flex flex-col gap-1">
        <Button
          type="button"
          variant="outline"
          disabled={publishHint !== null || publish.isPending}
          aria-describedby={
            publishHint ? 'competition-publish-hint' : undefined
          }
          onClick={() => {
            setError(null)
            setNotice(null)
            publish.mutate()
          }}
          data-testid={CompetitionAdminTestIds.PUBLISH}
        >
          {publish.isPending ? copy.publish.publishing : copy.publish.button}
        </Button>
        {publishHint && (
          <p
            id="competition-publish-hint"
            className="text-xs text-fg-subtle"
            data-testid={CompetitionAdminTestIds.PUBLISH_HINT}
          >
            {publishHint}
          </p>
        )}
      </div>
    ) : null

  return (
    <div className="space-y-8">
      <BackLink
        to={paths.adminCompetitions.getHref()}
        label={copy.backToList}
      />
      <header className="flex flex-wrap items-center gap-3">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {`${copy.editTitlePrefix} ${competition.name}`}
        </h1>
        <Badge
          text={statuses[competition.status]}
          colorScheme={competition.status === 'DRAFT' ? 'amber' : 'success'}
          data-testid={CompetitionAdminTestIds.STATUS}
        />
        {competition.status !== 'DRAFT' && (
          <Link
            to={paths.competition.getHref(competition.slug)}
            className="text-sm font-semibold text-accent underline-offset-2 hover:underline"
          >
            {copy.list.viewLink}
          </Link>
        )}
      </header>
      {readOnly && (
        <p className="text-sm text-fg-muted">{copy.edit.readOnly}</p>
      )}
      {manage && (
        <div className="flex flex-wrap items-start gap-3">
          <CompetitionFinishAction competition={competition} />
          <CompetitionCancelAction
            competition={competition}
            hasFailedRefunds={hasFailedRefunds}
          />
        </div>
      )}
      {manage && (
        <CompetitionForm
          key={revision}
          initialValues={toFormValues(competition)}
          initialDivisions={competition.divisions}
          existingVenue={competition.venue}
          existingCurrency={competition.currency}
          readOnly={readOnly}
          submitLabel={copy.edit.submit}
          savingLabel={copy.edit.saving}
          isSaving={save.isPending}
          error={error}
          notice={notice}
          onDirty={() => {
            setDirty(true)
            setNotice(null)
          }}
          onSubmit={command => {
            setError(null)
            setNotice(null)
            save.mutate(command)
          }}
          actions={publishAction}
        />
      )}
      {(competition.status === 'PUBLISHED' ||
        competition.status === 'FINISHED') && (
        <DivisionResults competition={competition} />
      )}
      {competition.status !== 'DRAFT' && (
        <AdminSignUps competition={competition} />
      )}
    </div>
  )
}

const AdminCompetition = function AdminCompetition(): JSX.Element {
  const { id = '' } = useParams()
  const { data, error, refetch } = useQuery({
    queryKey: ['admin-competition', id],
    queryFn: () => getAdminCompetition(id),
    enabled: id !== '',
  })

  if (data) {
    return <CompetitionEditor competition={data} />
  }
  if (isAxiosError(error) && error.response?.status === 404) {
    return (
      <p role="status" className="text-sm text-fg-muted">
        {copy.edit.notFound}
      </p>
    )
  }
  if (refusedForLocation(error)) {
    return (
      <p role="status" className="text-sm text-fg-muted">
        {uiContent.staff.notYourLocation.message}
      </p>
    )
  }
  if (error) {
    return (
      <ErrorState
        message={copy.edit.loadFailed}
        onRetry={() => void refetch()}
      />
    )
  }
  return <LoadingState />
}

export default function AdminCompetitionPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signIn.message} area="competitions">
      <AdminCompetition />
    </AdminFrame>
  )
}
