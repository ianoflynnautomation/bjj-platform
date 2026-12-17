import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { ReadinessPanel } from '@/features/gym/components/readiness-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.readiness

/** Who is ready, and recording a promotion (spec 010 slice S4, #9231, #9232). */
export default function AdminBeltsReadinessPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const beltTracking = useFeatureFlag('BeltTracking')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="beltReadiness">
      {beltTracking ? <ReadinessPanel /> : null}
    </AdminFrame>
  )
}
