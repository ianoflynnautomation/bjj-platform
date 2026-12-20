import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { MyBillingPanel } from '@/features/billing/components/my-billing-panel'
import { MemberAppFrame } from '@/features/member-app/components/member-app-frame'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.billing.mine

/** `/m/billing` (Billing): the signed-in payer's invoices and payment method (#9215). */
export default function MemberBillingPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <PageLayout>
      <MemberAppFrame>
        <div className="space-y-6">
          <header className="space-y-2">
            <h1 className="display-expanded text-3xl font-bold text-fg">
              {copy.heading}
            </h1>
            <p className="text-sm text-fg-subtle">{copy.intro}</p>
          </header>
          <AccountSignInGate>
            <MyBillingPanel />
          </AccountSignInGate>
        </div>
      </MemberAppFrame>
    </PageLayout>
  )
}
