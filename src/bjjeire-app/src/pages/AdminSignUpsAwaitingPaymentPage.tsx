import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { SignUpsAwaitingPayment } from '@/features/competition-admin/components/sign-ups-awaiting-payment'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.admin.awaitingPayment

/** Sign-ups awaiting payment across every competition, under the Competitions tab (#8003). */
export default function AdminSignUpsAwaitingPaymentPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame
      signInMessage={uiContent.competitionAdmin.signIn.message}
      area="signUpsAwaitingPayment"
    >
      <div className="space-y-6">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
        <SignUpsAwaitingPayment />
      </div>
    </AdminFrame>
  )
}
