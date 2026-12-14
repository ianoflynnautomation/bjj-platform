import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { PlansPanel } from '@/features/gym/components/plans-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.plans

/** Membership plans. The owner's and a manager's, while Gym is on. */
export default function AdminPlansPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const gym = useFeatureFlag('Gym')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="plans">
      {gym ? <PlansPanel /> : null}
    </AdminFrame>
  )
}
