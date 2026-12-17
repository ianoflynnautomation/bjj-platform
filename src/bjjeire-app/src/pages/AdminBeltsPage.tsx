import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { BeltSystemsPanel } from '@/features/gym/components/belt-systems-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.belts

/** Belt systems and requirements. The owner's, while Belt tracking is on (spec 010 slice S4, #9230). */
export default function AdminBeltsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const beltTracking = useFeatureFlag('BeltTracking')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="belts">
      {beltTracking ? <BeltSystemsPanel /> : null}
    </AdminFrame>
  )
}
