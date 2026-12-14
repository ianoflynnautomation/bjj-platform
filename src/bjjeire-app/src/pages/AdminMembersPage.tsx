import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { MembersPanel } from '@/features/gym/components/members-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.members

/** Members, while Gym is on (spec 010 slice S2). */
export default function AdminMembersPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const gym = useFeatureFlag('Gym')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="members">
      {gym ? <MembersPanel /> : null}
    </AdminFrame>
  )
}
