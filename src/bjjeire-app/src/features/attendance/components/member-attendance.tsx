import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { formatDublinDateTime } from '@/utils/dublin-time'
import { useMemberAttendance } from '../hooks/use-attendance'
import { classLabel, methodLabel } from '../utils/attendance-format'

const copy = uiContent.kiosk.attendance.history

interface MemberAttendanceProps {
  memberId: string
}

/** The classes a member attended, on their profile (#9220). */
export const MemberAttendance = function MemberAttendance({
  memberId,
}: MemberAttendanceProps): JSX.Element {
  const attendance = useMemberAttendance(memberId)
  const rows = attendance.data?.data ?? []

  return (
    <section className="space-y-4" data-testid={KioskTestIds.MEMBER_ATTENDANCE}>
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {attendance.isPending && <LoadingState message={copy.heading} />}
      {attendance.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void attendance.refetch()}
        />
      )}
      {attendance.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-1">
          {rows.map(row => (
            <li
              key={row.id}
              className="text-sm text-fg"
              data-testid={KioskTestIds.MEMBER_ATTENDANCE_ROW}
            >
              {row.sessionId
                ? classLabel(row)
                : `${classLabel(row)}, ${formatDublinDateTime(row.at)}`}
              <span className="text-fg-muted"> {methodLabel(row.method)}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
