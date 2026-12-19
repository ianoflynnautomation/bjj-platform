import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { AttendanceAnalyticsPanel } from '@/features/insights/components/attendance-analytics-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.insights.analytics

/** Peak hours and which classes fill, while Attendance analytics is on (spec 010 slice S10, #9300, #9301). */
export default function AdminAttendanceAnalyticsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const analytics = useFeatureFlag('AttendanceAnalytics')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="reports">
      {analytics ? <AttendanceAnalyticsPanel /> : null}
    </AdminFrame>
  )
}
