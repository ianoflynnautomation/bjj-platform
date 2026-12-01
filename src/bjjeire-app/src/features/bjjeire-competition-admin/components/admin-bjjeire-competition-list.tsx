import type { JSX } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { Badge } from '@/components/ui/badge/badge'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { BjjEireCompetitionAdminTestIds } from '@/constants/bjjEireCompetitionDataTestIds'
import { formatDate } from '@/utils/date-utils'
import { ADMIN_BJJEIRE_COMPETITIONS_KEY } from '../api/query-keys'
import { getAdminBjjEireCompetitions } from '../api/bjjeire-competition-admin-api'

const { list } = uiContent.bjjEireCompetitionAdmin
const { statuses } = uiContent.bjjEireCompetitions
const { openFilter } = uiContent.admin

const linkClass =
  'rounded-sm text-sm font-semibold text-primary-700 underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus dark:text-primary-300'

const STATUS_COLOURS = {
  DRAFT: 'amber',
  PUBLISHED: 'emerald',
  CANCELLED: 'red',
  FINISHED: 'slate',
} as const

export const AdminBjjEireCompetitionList =
  function AdminBjjEireCompetitionList(): JSX.Element {
    // ?open=true, from the overview's count, lists exactly the competitions open for sign-up (#8003).
    const [searchParams] = useSearchParams()
    const openOnly = searchParams.get('open') === 'true'
    const { data, isLoading, error, refetch } = useQuery({
      queryKey: openOnly
        ? [...ADMIN_BJJEIRE_COMPETITIONS_KEY, 'open']
        : ADMIN_BJJEIRE_COMPETITIONS_KEY,
      queryFn: () => getAdminBjjEireCompetitions(openOnly),
    })

    const notice = openOnly && (
      <p
        className="flex flex-wrap items-center gap-3 text-sm text-fg-subtle"
        data-testid={AdminTestIds.OPEN_FILTER_NOTICE}
      >
        {openFilter.showing}
        <Link
          to={paths.adminBjjEireCompetitions.getHref()}
          className={linkClass}
        >
          {openFilter.showAll}
        </Link>
      </p>
    )

    if (isLoading) {
      return <LoadingState />
    }
    if (error) {
      return (
        <ErrorState message={list.loadFailed} onRetry={() => void refetch()} />
      )
    }
    const bjjEireCompetitions = data?.data ?? []
    if (bjjEireCompetitions.length === 0) {
      return (
        <div className="space-y-3">
          {notice}
          <p className="text-sm text-fg-subtle">{list.empty}</p>
        </div>
      )
    }
    return (
      <div className="space-y-3">
        {notice}
        <ul
          aria-label={list.ariaLabel}
          className="divide-y divide-hairline overflow-hidden rounded-xl bg-surface-solid ring-1 ring-hairline"
          data-testid={BjjEireCompetitionAdminTestIds.LIST}
        >
          {bjjEireCompetitions.map(bjjEireCompetition => (
            <li
              key={bjjEireCompetition.id}
              className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
              data-testid={BjjEireCompetitionAdminTestIds.LIST_ITEM}
            >
              <div>
                <p className="font-semibold text-fg">
                  {bjjEireCompetition.name}
                </p>
                <p className="text-sm text-fg-subtle">
                  {formatDate(bjjEireCompetition.date)}
                </p>
              </div>
              <div className="flex items-center gap-3">
                <Badge
                  text={statuses[bjjEireCompetition.status]}
                  colorScheme={STATUS_COLOURS[bjjEireCompetition.status]}
                  data-testid={BjjEireCompetitionAdminTestIds.LIST_ITEM_STATUS}
                />
                <Link
                  to={paths.adminBjjEireCompetition.getHref(
                    bjjEireCompetition.id
                  )}
                  aria-label={`${list.editLink}: ${bjjEireCompetition.name}`}
                  className={linkClass}
                >
                  {list.editLink}
                </Link>
              </div>
            </li>
          ))}
        </ul>
      </div>
    )
  }
