import type { JSX } from 'react'
import { Link } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AccountOrdersTestIds } from '@/constants/accountDataTestIds'
import { OrderPageTestIds } from '@/constants/merchDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { AccountTabs } from '@/features/account/components/account-tabs'
import { useOwnProfile } from '@/features/account/hooks/useOwnProfile'
import {
  useOwnOrders,
  useResumeOwnCheckout,
} from '@/features/merch/hooks/useOwnOrders'
import { formatPrice } from '@/features/merch/utils/merch-format'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const { orders } = uiContent.account
const { order: orderCopy, basket } = uiContent.merch

const PLACED = new Intl.DateTimeFormat('en-IE', {
  dateStyle: 'medium',
  timeZone: 'Europe/Dublin',
})

const OwnOrders = function OwnOrders(): JSX.Element {
  const list = useOwnOrders()
  const resume = useResumeOwnCheckout()

  if (list.isPending) {
    return <LoadingState />
  }
  if (list.isError) {
    return (
      <ErrorState
        message={orders.loadFailed}
        onRetry={() => void list.refetch()}
      />
    )
  }
  if (list.data.length === 0) {
    return (
      <p
        className="rounded-xl bg-surface-solid p-6 text-sm text-fg ring-1 ring-hairline"
        data-testid={AccountOrdersTestIds.EMPTY}
      >
        {orders.empty}
      </p>
    )
  }
  return (
    <div className="space-y-3">
      <ul className="space-y-3">
        {list.data.map(order => (
          <li
            key={order.id}
            className="rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
            data-testid={AccountOrdersTestIds.ROW}
          >
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <Link
                to={paths.accountOrder.getHref(order.id)}
                className="font-bold text-primary-700 underline-offset-2 hover:underline dark:text-primary-300"
                aria-label={orders.view(order.number)}
                data-testid={AccountOrdersTestIds.ROW_LINK}
              >
                {orderCopy.title(order.number)}
              </Link>
              <span
                className="rounded-full bg-muted px-3 py-1 text-xs font-semibold text-fg"
                data-testid={AccountOrdersTestIds.ROW_STATUS}
              >
                {orderCopy.statuses[order.status]}
              </span>
            </div>
            <p className="mt-1 text-sm text-fg-subtle">
              {orders.placedOn(PLACED.format(new Date(order.createdAt)))} ·{' '}
              {orders.itemCount(order.itemCount)} ·{' '}
              {formatPrice(order.totalCents, order.currency)}
            </p>
            <p className="mt-1 text-sm text-fg">
              {order.lines
                .map(
                  line =>
                    `${line.productName}, ${basket.size(line.sizeId)} × ${line.quantity}`
                )
                .join('; ')}
            </p>
            {order.canResumePayment && (
              <Button
                className="mt-3"
                onClick={() => resume.resume(order.id)}
                disabled={resume.isPending}
                data-testid={AccountOrdersTestIds.ROW_RESUME}
              >
                {resume.isPending ? orderCopy.resuming : orderCopy.resume}
              </Button>
            )}
          </li>
        ))}
      </ul>
      {resume.error !== null && (
        <p
          role="alert"
          className="text-sm font-semibold text-danger-600 dark:text-danger-400"
          data-testid={OrderPageTestIds.ERROR}
        >
          {resume.error}
        </p>
      )}
    </div>
  )
}

/**
 * Said when the sign-in vouched for no email: then guest orders cannot appear
 * here, only orders placed while signed in (#7013, research R3).
 */
const UnverifiedEmailNotice =
  function UnverifiedEmailNotice(): JSX.Element | null {
    const profile = useOwnProfile()
    if (profile.data === undefined || profile.data.emailVerified) {
      return null
    }
    return (
      <p
        role="status"
        className="rounded-xl bg-surface-solid p-4 text-sm text-fg ring-1 ring-hairline"
        data-testid={AccountOrdersTestIds.UNVERIFIED_EMAIL}
      >
        {orders.unverifiedEmail}
      </p>
    )
  }

/**
 * `/account/orders` (Merch): every order linked to the account, newest first:
 * those placed signed in and guest orders under the verified email (#7008,
 * #7012).
 */
export default function AccountOrdersPage(): JSX.Element {
  useDocumentTitle(orders.documentTitle)
  return (
    <PageLayout>
      <div className="space-y-6" data-testid={AccountOrdersTestIds.ROOT}>
        <AccountTabs />
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {orders.heading}
        </h1>
        <AccountSignInGate>
          <UnverifiedEmailNotice />
          <OwnOrders />
        </AccountSignInGate>
      </div>
    </PageLayout>
  )
}
