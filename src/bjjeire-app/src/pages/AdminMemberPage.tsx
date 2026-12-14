import type { JSX } from 'react'
import { useParams } from 'react-router'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { MemberPanel } from '@/features/gym/components/member-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.member

/** One member, and a hand payment where Billing is off (spec 010 slice S2). */
export default function AdminMemberPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const gym = useFeatureFlag('Gym')
  const { id } = useParams()
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="members">
      {gym && id !== undefined ? <MemberPanel memberId={id} /> : null}
    </AdminFrame>
  )
}
