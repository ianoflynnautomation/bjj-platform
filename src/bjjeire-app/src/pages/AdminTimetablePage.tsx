import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { TimetablePanel } from '@/features/gym/components/timetable-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.gym.timetable

/** Classes and sessions. The owner's and a manager's, while Gym is on. */
export default function AdminTimetablePage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const gym = useFeatureFlag('Gym')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="timetable">
      {gym ? <TimetablePanel /> : null}
    </AdminFrame>
  )
}
