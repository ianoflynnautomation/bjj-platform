import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { MemberInsightsPanel } from '@/features/insights/components/member-insights-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.insights.memberInsights

/** Who is thriving and who is drifting, while Member insights is on (spec 010 slice S12, #9320 to #9324). */
export default function AdminMemberInsightsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const memberInsights = useFeatureFlag('MemberInsights')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="memberInsights">
      {memberInsights ? <MemberInsightsPanel /> : null}
    </AdminFrame>
  )
}
