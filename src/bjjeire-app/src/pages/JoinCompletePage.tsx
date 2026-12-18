import type { JSX } from 'react'
import { Link } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.billing.joinComplete

/**
 * `/join/complete`: where the payment provider sends a new member back. It confirms nothing: the first charge is
 * made when the provider's event says the method was saved (ADR-0033).
 */
export default function JoinCompletePage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <PageLayout>
      <section
        className="mx-auto max-w-2xl space-y-4"
        data-testid={BillingTestIds.JOIN_COMPLETE}
      >
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg">{copy.intro}</p>
        <Link
          to={paths.memberBilling.getHref()}
          className="text-sm font-semibold text-accent underline-offset-2 hover:underline"
        >
          {copy.billingLink}
        </Link>
      </section>
    </PageLayout>
  )
}
