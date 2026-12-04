import type { JSX } from 'react'
import PageErrorBoundary from '@/components/error/page-error-boundary'
import PageLayout from '@/components/layout/page-layout'
import { ContentRenderer } from '@/components/ui/state/content-renderer-state'
import { uiContent } from '@/config/ui-content'
import { CompetitionsPageHeader } from '@/features/competitions/components/competitions-page-header'
import { FeaturedCompetitions } from '@/features/competitions/components/featured-competitions'
import { useUpcomingCompetitions } from '@/features/competitions/hooks/useUpcomingCompetitions'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const { errors, noData } = uiContent.competitions

/**
 * Competitions: this organisation's own upcoming competitions only, with no list of
 * other organisers' and no search over them (spec 006, #9006). When none is
 * upcoming it shows the page's empty state.
 */
export default function CompetitionsPage(): JSX.Element {
  useDocumentTitle(uiContent.competitions.documentTitle)
  const upcoming = useUpcomingCompetitions()

  return (
    <PageErrorBoundary errorMessage={errors.loadFailed}>
      <PageLayout>
        <CompetitionsPageHeader />
        <section aria-live="polite" aria-busy={upcoming.isFetching}>
          <ContentRenderer
            isLoading={upcoming.isLoading}
            isFetching={upcoming.isFetching}
            fetchError={upcoming.error}
            formattedErrorMessage={errors.loadFailed}
            onRetry={() => void upcoming.refetch()}
            data={upcoming.data?.data}
            renderDataComponent={competitions => (
              <FeaturedCompetitions upcoming={competitions} />
            )}
            noDataTitle={noData.title}
            noDataMessageLine1={noData.messageLine1}
            noDataMessageLine2={noData.messageLine2}
            isInitialLoad={upcoming.isLoading}
          />
        </section>
      </PageLayout>
    </PageErrorBoundary>
  )
}
