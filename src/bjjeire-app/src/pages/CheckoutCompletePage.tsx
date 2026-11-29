import { useEffect, type JSX } from 'react'
import { Link, useSearchParams } from 'react-router'
import PageErrorBoundary from '@/components/error/page-error-boundary'
import PageLayout from '@/components/layout/page-layout'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { CheckoutCompleteTestIds } from '@/constants/merchDataTestIds'
import { useCheckoutStatus } from '@/features/merch/hooks/useCheckoutStatus'
import { clearBasket } from '@/features/merch/utils/basket'
import { forgetOpenCheckout } from '@/features/merch/utils/open-checkout'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { buttonVariants } from '@/lib/button-variants'

const { checkoutComplete: copy } = uiContent.merch

const panelClass =
  'my-10 space-y-4 rounded-xl bg-surface-solid p-6 text-center shadow-card ring-1 ring-hairline'

/**
 * `/shop/checkout/complete?session_id=…`, where Stripe returns the shopper
 * (#7011, FR-014a). It shows the order number and whether payment is confirmed,
 * and nothing personal; the order itself is read in the account.
 */
export default function CheckoutCompletePage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const [searchParams] = useSearchParams()
  const session = searchParams.get('session_id')
  const { status, isLoading, gaveUpPolling } = useCheckoutStatus(session)
  const confirmed = status?.paymentState === 'CONFIRMED'

  useEffect(() => {
    // Bought: the basket that paid for this order is spent, and there is nothing to return to.
    if (confirmed) {
      clearBasket()
      forgetOpenCheckout()
    }
  }, [confirmed])

  let content: JSX.Element
  if (status) {
    const message =
      gaveUpPolling && status.paymentState === 'AWAITING_PAYMENT'
        ? copy.stillConfirming
        : copy.states[status.paymentState]
    content = (
      <div className={panelClass} data-testid={CheckoutCompleteTestIds.ROOT}>
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p
          className="text-lg font-semibold text-fg"
          data-testid={CheckoutCompleteTestIds.NUMBER}
        >
          {copy.number(status.orderNumber)}
        </p>
        <p
          role="status"
          className="text-fg"
          data-testid={CheckoutCompleteTestIds.STATE}
        >
          {message}
        </p>
        {status.paymentState === 'NOT_PAID' ? (
          <Link
            to={paths.basket.getHref()}
            className={buttonVariants({ variant: 'solid' })}
          >
            {copy.backToBasket}
          </Link>
        ) : (
          <div className="space-y-1">
            <Link
              to={paths.accountOrders.getHref()}
              className={buttonVariants({ variant: 'solid' })}
              data-testid={CheckoutCompleteTestIds.VIEW_ORDER}
            >
              {copy.viewOrder}
            </Link>
            <p className="text-sm text-fg-subtle">{copy.viewOrderHint}</p>
          </div>
        )}
      </div>
    )
  } else if (isLoading) {
    content = <LoadingState />
  } else {
    // An unknown or old session, or none: a 3-D Secure app can open the return in a fresh tab.
    content = (
      <div
        role="status"
        className={panelClass}
        data-testid={CheckoutCompleteTestIds.NOT_FOUND}
      >
        <h1 className="text-lg font-bold text-fg">{copy.heading}</h1>
        <p className="text-fg">{copy.notFound}</p>
      </div>
    )
  }

  return (
    <PageErrorBoundary errorMessage={copy.notFound}>
      <PageLayout>
        <div className="mx-auto max-w-xl">{content}</div>
      </PageLayout>
    </PageErrorBoundary>
  )
}
