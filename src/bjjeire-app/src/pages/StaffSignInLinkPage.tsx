import type { JSX } from 'react'
import { useSearchParams } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import { StaffLinkRedeem } from '@/features/staff/components/staff-link-redeem'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.staff.link

/** Where an emailed staff link lands: an invitation, a sign-in link or a support link (spec 007, #9101, #9106). */
export default function StaffSignInLinkPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  return (
    <PageLayout>
      <div data-testid={StaffTestIds.LINK_PAGE}>
        <StaffLinkRedeem token={token} />
      </div>
    </PageLayout>
  )
}
