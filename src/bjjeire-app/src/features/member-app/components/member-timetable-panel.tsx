import type { JSX } from 'react'
import { isAxiosError } from 'axios'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { formatDublinDateTime } from '@/utils/dublin-time'
import { useMemberTimetable, useMyMemberships } from '../hooks/use-member-app'

const copy = uiContent.memberApp.timetable

/** This week's classes at the locations the member's memberships name (#9270). */
export const MemberTimetablePanel =
  function MemberTimetablePanel(): JSX.Element {
    const memberships = useMyMemberships()
    const locationIds = [
      ...new Set((memberships.data ?? []).map(row => row.soldAtLocationId)),
    ].sort()
    const sessions = useMemberTimetable(locationIds)

    if (memberships.isPending) {
      return <LoadingState />
    }
    if (memberships.isError) {
      if (
        isAxiosError(memberships.error) &&
        memberships.error.response?.status === 404
      ) {
        return <p className="text-sm text-fg">{copy.notMember}</p>
      }
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void memberships.refetch()}
        />
      )
    }
    if (locationIds.length === 0) {
      return <p className="text-sm text-fg-muted">{copy.empty}</p>
    }
    if (sessions.isPending) {
      return <LoadingState />
    }
    if (sessions.isError) {
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void sessions.refetch()}
        />
      )
    }
    if (sessions.data.length === 0) {
      return <p className="text-sm text-fg-muted">{copy.empty}</p>
    }
    return (
      <ul aria-label={copy.heading} className="space-y-3">
        {sessions.data.map(session => (
          <li
            key={session.id}
            className="rounded-lg bg-surface-solid p-4 ring-1 ring-hairline"
            data-testid={GymTestIds.MEMBER_APP_SESSION}
          >
            <p className="text-sm font-semibold text-fg">
              {formatDublinDateTime(session.startsAt)}
            </p>
          </li>
        ))}
      </ul>
    )
  }
