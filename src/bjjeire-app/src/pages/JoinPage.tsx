import type { JSX } from 'react'
import { useSearchParams } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { JoinForm } from '@/features/billing/components/join-form'
import { InsightsNotice } from '@/features/gym/components/insights-notice'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.billing.join

/** `/join` (Billing): choose a plan, sign the waiver and save a payment method (#9211, #9212, #9213), and the member insights notice (#9324). */
export default function JoinPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const [params] = useSearchParams()
  return (
    <PageLayout>
      <div className="mx-auto max-w-2xl space-y-6">
        <header className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </header>
        <InsightsNotice dataTestId={GymTestIds.INSIGHTS_NOTICE} />
        <JoinForm linkedLocationId={params.get('location')} />
      </div>
    </PageLayout>
  )
}
