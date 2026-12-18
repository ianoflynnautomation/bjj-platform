import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { TrialForm } from '@/features/booking/components/trial-form'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.booking.trial

/** `/trial` (Booking): a visitor books a trial class with a name and an email (#9244). */
export default function TrialPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <PageLayout>
      <div className="mx-auto max-w-2xl space-y-6">
        <header className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </header>
        <TrialForm />
      </div>
    </PageLayout>
  )
}
