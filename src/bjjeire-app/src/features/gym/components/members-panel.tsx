import type { JSX } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useMembers } from '../hooks/useGymAdmin'

const copy = uiContent.gym.members

export const MembersPanel = function MembersPanel(): JSX.Element {
  const [params, setParams] = useSearchParams()
  const unpaid = params.get('unpaid') === 'true'
  const members = useMembers(unpaid)
  const rows = members.data?.data ?? []

  return (
    <section className="space-y-8" data-testid={GymTestIds.MEMBERS}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      <div className="flex flex-wrap gap-2">
        <Button
          type="button"
          variant={unpaid ? 'outline' : 'solid'}
          size="sm"
          onClick={() => setParams({})}
          data-testid={GymTestIds.ALL_MEMBERS}
        >
          {copy.all}
        </Button>
        <Button
          type="button"
          variant={unpaid ? 'solid' : 'outline'}
          size="sm"
          onClick={() => setParams({ unpaid: 'true' })}
          data-testid={GymTestIds.UNPAID}
        >
          {copy.unpaid}
        </Button>
      </div>
      {members.isPending && <LoadingState message={copy.heading} />}
      {members.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void members.refetch()}
        />
      )}
      {members.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {members.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.listLabel} className="space-y-2">
          {rows.map(member => (
            <li key={member.id} data-testid={GymTestIds.MEMBER_ROW}>
              <Link
                to={paths.adminMember.getHref(member.id)}
                className="text-sm font-semibold text-fg underline-offset-2 hover:underline"
              >
                {member.name}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
