import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { AttendancePanel } from '@/features/attendance/components/attendance-panel'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.kiosk.attendance

/** Who checked in, while Attendance is on (spec 010 slice S3). */
export default function AdminAttendancePage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const attendance = useFeatureFlag('Attendance')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="attendance">
      {attendance ? <AttendancePanel /> : null}
    </AdminFrame>
  )
}
