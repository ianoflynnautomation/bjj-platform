import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AccessLogPanel } from '@/features/access/components/access-log-panel'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.kiosk.accessLog

/** Every attempt to come in, while Facility Access is on (spec 010 slice S3). */
export default function AdminAccessLogPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const facilityAccess = useFeatureFlag('FacilityAccess')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="accessLog">
      {facilityAccess ? <AccessLogPanel /> : null}
    </AdminFrame>
  )
}
