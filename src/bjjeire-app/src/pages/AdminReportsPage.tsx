import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { ReportsPanel } from '@/features/insights/components/reports-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.insights.reports

/** Reports, export and scheduled emails, while Reporting is on (spec 010 slice S10, #9290 to #9293). */
export default function AdminReportsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const reporting = useFeatureFlag('Reporting')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="reports">
      {reporting ? <ReportsPanel /> : null}
    </AdminFrame>
  )
}
