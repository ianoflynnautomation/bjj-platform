import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { UnavailablePageTestIds } from '@/constants/commonDataTestIds'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** Shown when competitions and the shop are both off (#9163). No organisation story. */
export default function UnavailablePage(): JSX.Element {
  useDocumentTitle(uiContent.unavailable.documentTitle)

  return (
    <PageLayout>
      <section
        className="mx-auto max-w-2xl py-10 text-center sm:py-12"
        data-testid={UnavailablePageTestIds.PAGE}
      >
        <h1
          className="text-3xl font-bold text-fg"
          data-testid={UnavailablePageTestIds.HEADING}
        >
          {uiContent.unavailable.title}
        </h1>
        <p className="mt-4 text-lg text-fg-subtle">
          {uiContent.unavailable.body}
        </p>
      </section>
    </PageLayout>
  )
}
