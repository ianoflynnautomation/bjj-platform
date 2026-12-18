import type { JSX } from 'react'
import { Navigate } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { TodayDashboard } from '@/features/insights/components/today-dashboard'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.insights.dashboard

/**
 * Where the gym stands today (spec 010 slice S5, #9280 to #9283). While
 * Dashboard is off, the merch sales dashboard that used to live at this path
 * takes its visitors instead, and that page decides who may see it. With
 * neither on, the address lands on the default page, as an absent tab does (#8005).
 */
export default function AdminDashboardPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const dashboard = useFeatureFlag('Dashboard')
  const merch = useFeatureFlag('Merch')
  if (!dashboard) {
    return (
      <Navigate
        to={merch ? paths.adminShopDashboard.getHref() : paths.home.getHref()}
        replace
      />
    )
  }
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="dashboard">
      <TodayDashboard />
    </AdminFrame>
  )
}
