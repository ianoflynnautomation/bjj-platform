import type { JSX } from 'react'
import { Link } from 'react-router'
import Pagination from '@/components/ui/grid/pagination'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { formatEntryFee } from '@/features/competitions/utils/competition-format'
import { divisionLabel } from '@/features/registrations/utils/registration-format'
import { usePaginatedQuery } from '@/hooks/usePaginatedQuery'
import type { AdminRegistrationDto } from '@/types/registrations'
import { formatDate } from '@/utils/date-utils'
import { getSignUpsAwaitingPayment } from '../api/competition-admin-api'
import { SIGN_UPS_AWAITING_PAYMENT_KEY } from '../api/query-keys'

const { awaitingPayment: copy } = uiContent.admin

const cellClass = 'px-3 py-3 align-top text-sm text-fg'
const headClass =
  'px-3 py-2 text-left text-xs font-semibold uppercase tracking-wider text-fg-subtle'
const linkClass =
  'rounded-sm font-semibold text-accent underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'

/**
 * Sign-ups awaiting payment in every competition: exactly what the overview's
 * count counts (#8003). Each row links to its competition, where the organiser
 * acts on it.
 */
export const SignUpsAwaitingPayment =
  function SignUpsAwaitingPayment(): JSX.Element {
    const list = usePaginatedQuery<AdminRegistrationDto, { page?: number }>({
      queryKeyBase: [...SIGN_UPS_AWAITING_PAYMENT_KEY],
      fetchFn: ({ page }) => getSignUpsAwaitingPayment(page ?? 1),
      initialParams: { page: 1 },
    })

    if (list.isLoading) {
      return <LoadingState />
    }
    if (list.error) {
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void list.refetch()}
        />
      )
    }
    const rows = list.data ?? []
    if (rows.length === 0) {
      return (
        <p
          className="text-sm text-fg-subtle"
          data-testid={AdminTestIds.AWAITING_PAYMENT_EMPTY}
        >
          {copy.empty}
        </p>
      )
    }
    // A coach and front desk are sent no amounts, so they get no fee column (#9107).
    const showsAmounts = rows.some(row => typeof row.amountCents === 'number')
    return (
      <div className="space-y-4">
        <div className="overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline">
          <table
            className="w-full"
            aria-label={copy.ariaLabel}
            data-testid={AdminTestIds.AWAITING_PAYMENT_LIST}
          >
            <thead className="border-b border-hairline">
              <tr>
                <th scope="col" className={headClass}>
                  {copy.nameColumn}
                </th>
                <th scope="col" className={headClass}>
                  {copy.competitionColumn}
                </th>
                <th scope="col" className={headClass}>
                  {copy.divisionColumn}
                </th>
                {showsAmounts && (
                  <th scope="col" className={headClass}>
                    {copy.amountColumn}
                  </th>
                )}
                <th scope="col" className={headClass}>
                  {copy.startedColumn}
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {rows.map(row => (
                <tr
                  key={row.registrationId}
                  data-testid={AdminTestIds.AWAITING_PAYMENT_ROW}
                >
                  <td className={cellClass}>
                    <span className="block font-semibold">
                      {row.displayName}
                    </span>
                    {row.email && (
                      <span className="block text-fg-subtle">{row.email}</span>
                    )}
                    {row.paymentUnconfirmed && (
                      <span className="block text-warning-700 dark:text-warning-300">
                        {copy.paymentUnconfirmed}
                      </span>
                    )}
                  </td>
                  <td className={cellClass}>
                    <Link
                      to={paths.adminCompetition.getHref(row.competitionId)}
                      className={linkClass}
                    >
                      {row.competitionName ?? copy.unknownCompetition}
                    </Link>
                  </td>
                  <td className={cellClass}>
                    {row.division ? divisionLabel(row.division) : ''}
                  </td>
                  {showsAmounts && (
                    <td className={cellClass}>
                      {typeof row.amountCents === 'number' &&
                        formatEntryFee(row.amountCents, row.currency)}
                    </td>
                  )}
                  <td className={cellClass}>
                    {row.createdAt ? formatDate(row.createdAt) : ''}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {list.pagination && (
          <Pagination
            currentPage={list.currentPage}
            pagination={list.pagination}
            onPageChange={list.handlePageChange}
          />
        )}
      </div>
    )
  }
