import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { PaymentsPanel } from '@/features/organisation/components/payments-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.payments

/**
 * The owner's payment accounts and the platform fee, shown while either
 * competitions or merch is on (spec 007 slice 6, #9120).
 */
export default function AdminPaymentsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="payments">
      <PaymentsPanel />
    </AdminFrame>
  )
}
