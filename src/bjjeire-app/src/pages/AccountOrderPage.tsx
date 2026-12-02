import type { JSX } from 'react'
import { Link, useParams } from 'react-router'
import { isAxiosError } from 'axios'
import PageLayout from '@/components/layout/page-layout'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { OrderPageTestIds } from '@/constants/merchDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { AccountTabs } from '@/features/account/components/account-tabs'
import { useAccountSession } from '@/features/account/hooks/useAccountSession'
import { useOwnProfile } from '@/features/account/hooks/useOwnProfile'
import { OrderDetails } from '@/features/merch/components/order-details'
import {
  useOwnOrder,
  useResumeOwnCheckout,
} from '@/features/merch/hooks/useOwnOrders'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { buttonVariants } from '@/lib/button-variants'
import type { AccountOrderDto } from '@/types/orders'

const { order: copy } = uiContent.merch

const HOLD_TIME = new Intl.DateTimeFormat('en-IE', {
  timeStyle: 'short',
  timeZone: 'Europe/Dublin',
})

function statusMessage(order: AccountOrderDto): string {
  switch (order.status) {
    case 'AWAITING_PAYMENT':
      return copy.awaiting
    case 'CONFIRMED':
      return copy.confirmed
    case 'DISPATCHED':
      return copy.dispatched(order.dispatch?.trackingReference ?? null)
    case 'EXPIRED':
      return copy.expired
    case 'REFUNDED':
      return order.refundStatus === 'REFUNDED'
        ? copy.refunded
        : copy.refundPending
  }
}

/**
 * An order this account cannot see: another account's, a guest order under
 * another email, or none at all, alike (#7010). An order mail's link leads
 * here when the shopper signed in with another email, so it names the email
 * signed in and offers to switch (#7018). Signing out brings the sign-in back
 * on this address, so the right email then opens the order.
 */
const NotInThisAccount = function NotInThisAccount(): JSX.Element {
  const profile = useOwnProfile()
  const session = useAccountSession()
  const email = profile.data?.email
  return (
    <div
      role="status"
      className="my-10 rounded-xl bg-surface-solid p-6 text-center shadow-card ring-1 ring-hairline"
      data-testid={OrderPageTestIds.NOT_FOUND}
    >
      <h1 className="text-lg font-bold text-fg">{copy.notFound.title}</h1>
      <p className="mt-1 text-sm text-fg-subtle">{copy.notFound.message}</p>
      {email !== undefined && email !== null && (
        <p className="mt-2 text-sm text-fg">
          {copy.notFound.signedInAs(email)}
        </p>
      )}
      <div className="mt-4 flex flex-wrap justify-center gap-3">
        <Link
          to={paths.accountOrders.getHref()}
          className={buttonVariants({ variant: 'solid' })}
        >
          {copy.backToOrders}
        </Link>
        <Button
          variant="outline"
          onClick={() => void session.signOut()}
          data-testid={OrderPageTestIds.OTHER_EMAIL}
        >
          {copy.notFound.otherEmail}
        </Button>
      </div>
    </div>
  )
}

interface OwnOrderProps {
  id: string
}

const OwnOrder = function OwnOrder({ id }: OwnOrderProps): JSX.Element {
  const query = useOwnOrder(id)
  const resume = useResumeOwnCheckout()
  const notFound =
    !/^[0-9a-f]{24}$/u.test(id) ||
    (isAxiosError(query.error) && query.error.response?.status === 404)

  if (notFound) {
    return <NotInThisAccount />
  }
  if (query.isPending) {
    return <LoadingState />
  }
  if (query.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void query.refetch()}
      />
    )
  }
  const order = query.data
  return (
    <article className="space-y-6" data-testid={OrderPageTestIds.ROOT}>
      <div className="space-y-2">
        <h1
          className="display-expanded text-3xl font-bold text-fg"
          data-testid={OrderPageTestIds.NUMBER}
        >
          {copy.title(order.number)}
        </h1>
        <p
          className="inline-block rounded-full bg-muted px-3 py-1 text-sm font-semibold text-fg"
          data-testid={OrderPageTestIds.STATUS}
        >
          {copy.statuses[order.status]}
        </p>
      </div>
      <div
        role="status"
        className="rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      >
        <p className="text-fg" data-testid={OrderPageTestIds.MESSAGE}>
          {statusMessage(order)}
        </p>
        {order.canResumePayment && order.holdExpiresAt && (
          <p className="mt-1 text-sm text-fg-subtle">
            {copy.holdUntil(HOLD_TIME.format(new Date(order.holdExpiresAt)))}
          </p>
        )}
        {order.canResumePayment && (
          <Button
            className="mt-4"
            onClick={() => resume.resume(order.id)}
            disabled={resume.isPending}
            data-testid={OrderPageTestIds.RESUME}
          >
            {resume.isPending ? copy.resuming : copy.resume}
          </Button>
        )}
        {order.status === 'EXPIRED' && (
          <Link
            to={paths.basket.getHref()}
            className={buttonVariants({ variant: 'solid', className: 'mt-4' })}
          >
            {copy.tryAgain}
          </Link>
        )}
        {resume.error !== null && (
          <p
            role="alert"
            className="mt-3 text-sm font-semibold text-danger-600 dark:text-danger-400"
            data-testid={OrderPageTestIds.ERROR}
          >
            {resume.error}
          </p>
        )}
      </div>
      <OrderDetails order={order} />
    </article>
  )
}

/**
 * `/account/orders/:id` (Merch): one order linked to the account (#7009). Any
 * other order reads as not in this account, as an unknown one does (#7010).
 * Every order mail links here (FR-015).
 */
export default function AccountOrderPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const { id = '' } = useParams()
  return (
    <PageLayout>
      <div className="space-y-6">
        <AccountTabs />
        <AccountSignInGate>
          <OwnOrder id={id} />
        </AccountSignInGate>
      </div>
    </PageLayout>
  )
}
