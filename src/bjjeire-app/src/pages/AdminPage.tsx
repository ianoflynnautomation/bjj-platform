import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { AdminOverview } from '@/features/admin/components/admin-overview'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.admin

/** The organiser's admin area: what needs doing, and a tab per part they manage (#8001, #8003). */
export default function AdminPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame>
      <h1 className="display-expanded text-3xl font-bold text-fg">
        {copy.heading}
      </h1>
      <AdminOverview />
    </AdminFrame>
  )
}
