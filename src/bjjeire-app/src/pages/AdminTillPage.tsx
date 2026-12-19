import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { TillPanel } from '@/features/pos/components/till-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.pos

/** The front desk's till, while Point of sale is on (spec 010 slice S9). */
export default function AdminTillPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const pointOfSale = useFeatureFlag('PointOfSale')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="till">
      {pointOfSale ? <TillPanel /> : null}
    </AdminFrame>
  )
}
