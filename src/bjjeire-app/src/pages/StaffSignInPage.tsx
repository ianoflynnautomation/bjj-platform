import type { JSX } from 'react'
import { useNavigate } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import { StaffSignInPanel } from '@/features/staff/components/staff-sign-in-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.staff.signIn

/** Staff sign-in with a passkey, or a request for an emailed link (spec 007, #9101). */
export default function StaffSignInPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const navigate = useNavigate()
  return (
    <PageLayout>
      <div data-testid={StaffTestIds.SIGN_IN_PAGE}>
        <StaffSignInPanel
          onSignedIn={() => void navigate(paths.admin.getHref())}
        />
      </div>
    </PageLayout>
  )
}
