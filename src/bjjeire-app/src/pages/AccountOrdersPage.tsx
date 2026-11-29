import type { JSX } from 'react'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { AccountOrdersTestIds } from '@/constants/accountDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { AccountTabs } from '@/features/account/components/account-tabs'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const { orders } = uiContent.account

/**
 * `/account/orders` (Merch): the account's orders section (#7002). The list of
 * linked orders comes with accounts User Story 2.
 */
export default function AccountOrdersPage(): JSX.Element {
  useDocumentTitle(orders.documentTitle)
  return (
    <PageLayout>
      <div className="space-y-6" data-testid={AccountOrdersTestIds.ROOT}>
        <AccountTabs />
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {orders.heading}
        </h1>
        <AccountSignInGate>
          <p
            className="rounded-xl bg-surface-solid p-6 text-sm text-fg ring-1 ring-hairline"
            data-testid={AccountOrdersTestIds.EMPTY}
          >
            {orders.empty}
          </p>
        </AccountSignInGate>
      </div>
    </PageLayout>
  )
}
