import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { useAttendance } from '../hooks/use-attendance'
import { groupByClass, methodLabel } from '../utils/attendance-format'
import { RefusalsSection } from './refusals-section'

const copy = uiContent.kiosk.attendance

export const AttendancePanel = function AttendancePanel(): JSX.Element {
  const attendance = useAttendance()
  const facilityAccess = useFeatureFlag('FacilityAccess')
  const classes = groupByClass(attendance.data?.data ?? [])

  return (
    <section className="space-y-6" data-testid={KioskTestIds.ATTENDANCE}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {facilityAccess && <RefusalsSection />}
      {attendance.isPending && <LoadingState message={copy.heading} />}
      {attendance.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void attendance.refetch()}
        />
      )}
      {attendance.isSuccess && classes.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {classes.map(group => (
        <section
          key={group.key}
          className="space-y-2"
          data-testid={KioskTestIds.ATTENDANCE_CLASS}
        >
          <h2 className="text-lg font-semibold text-fg">{group.label}</h2>
          <ul aria-label={group.label} className="space-y-2">
            {group.rows.map(row => (
              <li
                key={row.id}
                className="text-sm text-fg"
                data-testid={KioskTestIds.ATTENDANCE_ROW}
              >
                <span className="font-semibold">{row.memberName}</span>
                <span className="text-fg-muted">
                  {' '}
                  {methodLabel(row.method)}
                </span>
                {row.overrideReason ? (
                  <span className="text-fg-muted">
                    {` (${row.overrideReason})`}
                  </span>
                ) : null}
              </li>
            ))}
          </ul>
        </section>
      ))}
    </section>
  )
}
