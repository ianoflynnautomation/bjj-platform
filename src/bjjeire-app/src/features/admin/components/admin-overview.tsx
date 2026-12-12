import type { JSX } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button/button'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { getCompetitionAdminSummary } from '@/features/competition-admin/api/competition-admin-api'
import { COMPETITION_ADMIN_SUMMARY_KEY } from '@/features/competition-admin/api/query-keys'
import { useFeatureFlag } from '@/features/feature-flags'
import { getOrderAdminSummary } from '@/features/merch-admin/api/merch-admin-api'
import { ORDER_ADMIN_SUMMARY_KEY } from '@/features/merch-admin/api/query-keys'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'

const { overview: copy } = uiContent.admin

interface CountProps {
  label: string
  href: string
  value: number | undefined
  isLoading: boolean
  failed: boolean
  onRetry: () => void
}

/** One thing to do: what it is, how many, and a link to the list where the organiser acts on it. */
const Count = function Count({
  label,
  href,
  value,
  isLoading,
  failed,
  onRetry,
}: CountProps): JSX.Element {
  let figure: JSX.Element
  if (failed) {
    figure = (
      <span
        className="block text-sm text-danger-600 dark:text-danger-400"
        role="alert"
        data-testid={AdminTestIds.COUNT_ERROR}
      >
        {copy.loadFailed}
      </span>
    )
  } else if (isLoading || value === undefined) {
    figure = <span className="block h-9 w-12 animate-pulse rounded bg-muted" />
  } else {
    figure = (
      <span className="flex items-baseline gap-2">
        <span
          className="text-3xl font-bold text-fg"
          data-testid={AdminTestIds.COUNT_VALUE}
        >
          {value}
        </span>
        {value === 0 && (
          <span className="text-sm text-fg-subtle">{copy.nothingToDo}</span>
        )}
      </span>
    )
  }
  return (
    <li
      className="flex flex-col justify-between gap-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={AdminTestIds.COUNT}
    >
      <Link
        to={href}
        className="rounded-sm font-semibold text-primary-700 underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus dark:text-primary-300"
      >
        {label}
      </Link>
      {figure}
      {failed && (
        <Button variant="outline" size="sm" onClick={onRetry}>
          {copy.retry}
        </Button>
      )}
    </li>
  )
}

/**
 * What needs the organiser's attention (#8003). Each switched-on feature is
 * asked for its own counts, in parallel; one that fails says so and leaves
 * the others showing. A part that is off contributes nothing.
 */
export const AdminOverview = function AdminOverview(): JSX.Element {
  // The counts are money figures (FR-001a): a coach or front desk sees none, and is pointed at the tabs (#9103).
  const figures = mayUse(useStaff(), 'moneyFigures')
  const competitionsOn = useFeatureFlag('Competitions') && figures
  const shopOn = useFeatureFlag('Merch') && figures
  const shop = useQuery({
    queryKey: ORDER_ADMIN_SUMMARY_KEY,
    queryFn: getOrderAdminSummary,
    enabled: shopOn,
    retry: false,
  })
  const competitions = useQuery({
    queryKey: COMPETITION_ADMIN_SUMMARY_KEY,
    queryFn: getCompetitionAdminSummary,
    enabled: competitionsOn,
    retry: false,
  })

  return (
    <section
      aria-labelledby="admin-overview-heading"
      className="space-y-4"
      data-testid={AdminTestIds.OVERVIEW}
    >
      <h2 id="admin-overview-heading" className="text-xl font-bold text-fg">
        {copy.heading}
      </h2>
      <p className="text-sm text-fg-subtle">
        {figures ? copy.intro : uiContent.staff.overview.roleNote}
      </p>
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {shopOn && (
          <>
            <Count
              label={copy.counts.awaitingDispatch}
              href={paths.adminShopOrdersAwaitingDispatch.getHref()}
              value={shop.data?.awaitingDispatch}
              isLoading={shop.isLoading}
              failed={shop.isError}
              onRetry={() => void shop.refetch()}
            />
            <Count
              label={copy.counts.unsettledRefunds}
              href={paths.adminShopUnsettledRefunds.getHref()}
              value={shop.data?.unsettledRefunds}
              isLoading={shop.isLoading}
              failed={shop.isError}
              onRetry={() => void shop.refetch()}
            />
          </>
        )}
        {competitionsOn && (
          <>
            <Count
              label={copy.counts.openForSignUp}
              href={paths.adminCompetitionsOpen.getHref()}
              value={competitions.data?.openForSignUp}
              isLoading={competitions.isLoading}
              failed={competitions.isError}
              onRetry={() => void competitions.refetch()}
            />
            <Count
              label={copy.counts.awaitingPayment}
              href={paths.adminSignUpsAwaitingPayment.getHref()}
              value={competitions.data?.awaitingPayment}
              isLoading={competitions.isLoading}
              failed={competitions.isError}
              onRetry={() => void competitions.refetch()}
            />
          </>
        )}
      </ul>
    </section>
  )
}
