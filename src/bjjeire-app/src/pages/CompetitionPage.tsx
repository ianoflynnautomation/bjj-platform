import type { JSX } from 'react'
import { Link, useParams } from 'react-router'
import PageErrorBoundary from '@/components/error/page-error-boundary'
import PageLayout from '@/components/layout/page-layout'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { CompetitionPageTestIds } from '@/constants/competitionDataTestIds'
import { CompetitionCompetitors } from '@/features/registrations/components/competition-competitors'
import { CompetitionDetails } from '@/features/competitions/components/competition-details'
import { CompetitionLeaderboard } from '@/features/competitions/components/competition-leaderboard'
import { useCompetition } from '@/features/competitions/hooks/useCompetition'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { buttonVariants } from '@/lib/button-variants'

const { errors, notFound, documentTitle, documentTitleSuffix } =
  uiContent.competition

export default function CompetitionPage(): JSX.Element {
  const { slug = '' } = useParams()
  const {
    competition,
    isLoading,
    isNotFound,
    error,
    formattedErrorMessage,
    refetch,
  } = useCompetition(slug)
  useDocumentTitle(
    competition ? `${competition.name} ${documentTitleSuffix}` : documentTitle
  )

  let content: JSX.Element
  if (competition) {
    content = (
      <CompetitionDetails competition={competition}>
        {competition.status !== 'CANCELLED' && (
          <CompetitionLeaderboard competition={competition} />
        )}
        <CompetitionCompetitors competition={competition} />
      </CompetitionDetails>
    )
  } else if (isNotFound) {
    content = (
      <div
        role="status"
        className="my-10 rounded-xl bg-surface-solid p-6 text-center shadow-card ring-1 ring-hairline"
        data-testid={CompetitionPageTestIds.NOT_FOUND}
      >
        <h1 className="text-lg font-bold text-fg">{notFound.title}</h1>
        <p className="mt-1 text-sm text-fg-subtle">{notFound.message}</p>
        <Link
          to={paths.competitions.getHref()}
          className={buttonVariants({ variant: 'solid', className: 'mt-6' })}
        >
          {notFound.backLink}
        </Link>
      </div>
    )
  } else if (error && !isLoading) {
    content = (
      <ErrorState
        message={formattedErrorMessage}
        onRetry={() => void refetch()}
      />
    )
  } else {
    content = <LoadingState />
  }

  return (
    <PageErrorBoundary errorMessage={errors.loadOneFailed}>
      <PageLayout>{content}</PageLayout>
    </PageErrorBoundary>
  )
}
