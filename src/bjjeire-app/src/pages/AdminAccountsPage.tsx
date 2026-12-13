import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AccountAdminTestIds } from '@/constants/accountDataTestIds'
import { AccountLookup } from '@/features/account-admin/components/account-lookup'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.accountAdmin

/**
 * The organiser's account tools, the admin area's Accounts tab while either
 * competitions or merch is on (accounts User Story 7, #7030 to #7032).
 */
export default function AdminAccountsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="accounts">
      <div className="space-y-6" data-testid={AccountAdminTestIds.ROOT}>
        <div className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </div>
        <AccountLookup />
      </div>
    </AdminFrame>
  )
}
