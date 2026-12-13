import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { StaffPanel } from '@/features/staff/components/staff-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.staff.admin

/** The owner's staff logins and support access (spec 007, #9101, #9104 to #9106). */
export default function AdminStaffPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="staff">
      <StaffPanel />
    </AdminFrame>
  )
}
