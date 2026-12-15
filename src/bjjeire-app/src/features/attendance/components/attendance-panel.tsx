import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { useAttendance } from '../hooks/use-attendance'

const copy = uiContent.kiosk.attendance

export const AttendancePanel = function AttendancePanel(): JSX.Element {
  const attendance = useAttendance()
  const rows = attendance.data?.data ?? []

  return (
    <section className="space-y-6" data-testid={KioskTestIds.ATTENDANCE}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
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
      {attendance.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-2">
          {rows.map(row => (
            <li
              key={row.id}
              className="text-sm text-fg"
              data-testid={KioskTestIds.ATTENDANCE_ROW}
            >
              <span className="font-semibold">{row.memberName}</span>
              <span className="text-fg-muted"> {methodLabel(row.method)}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

function methodLabel(method: string): string {
  if (method === 'code') {
    return copy.methods.code
  }
  if (method === 'kiosk') {
    return copy.methods.kiosk
  }
  if (method === 'app') {
    return copy.methods.app
  }
  if (method === 'rollCall') {
    return copy.methods.rollCall
  }
  if (method === 'frontDesk') {
    return copy.methods.frontDesk
  }
  return method
}
