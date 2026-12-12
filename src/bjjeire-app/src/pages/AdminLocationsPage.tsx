import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { LocationsPanel } from '@/features/organisation/components/locations-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.organisation

/**
 * The organiser's locations, shown while either competitions or merch is on
 * (spec 007, #9110).
 */
export default function AdminLocationsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="locations">
      <LocationsPanel />
    </AdminFrame>
  )
}
