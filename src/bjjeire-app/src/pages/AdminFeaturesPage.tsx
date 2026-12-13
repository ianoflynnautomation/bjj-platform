import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { FeaturesPanel } from '@/features/features-admin/components/features-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.featuresAdmin

/** The owner's feature switches (spec 010 slice 1, #9200). Reachable with competitions and merch off. */
export default function AdminFeaturesPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="features">
      <FeaturesPanel />
    </AdminFrame>
  )
}
