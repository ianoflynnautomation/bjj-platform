import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { BillingAdminPanel } from '@/features/billing/components/billing-admin-panel'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.billing.admin

/** Discounts and each location's billing rules, while Billing is on (spec 010 slice S6). */
export default function AdminBillingPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const billing = useFeatureFlag('Billing')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="billing">
      {billing ? <BillingAdminPanel /> : null}
    </AdminFrame>
  )
}
