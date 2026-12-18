import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { SalesDashboard } from '@/features/merch-admin/components/sales-dashboard'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.merchAdmin.dashboard

/**
 * The organiser's sales and stock dashboard, the admin area's Sales tab while merch is on (#8005, User Story 6).
 * It moved to /admin/shop/dashboard when /admin/dashboard became the gym's today screen (spec 010 slice S5).
 */
export default function AdminShopDashboardPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame
      signInMessage={uiContent.merchAdmin.signInMessage}
      area="moneyFigures"
    >
      <div className="space-y-6">
        <div className="space-y-2">
          <h1 className="display-expanded text-3xl font-bold text-fg">
            {copy.heading}
          </h1>
          <p className="text-sm text-fg-subtle">{copy.intro}</p>
        </div>
        <SalesDashboard />
      </div>
    </AdminFrame>
  )
}
