import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { goToCheckout } from '@/lib/checkout-redirect'
import type { HostedPageDto } from '@/types/billing'
import {
  useMyBilling,
  usePayInvoice,
  useStartPaymentMethodUpdate,
} from '../hooks/useBilling'
import { methodLabel } from '../utils/billing-format'
import { InvoiceCard } from './invoice-card'

const copy = uiContent.billing.mine
const PAYABLE = ['open', 'pastDue']

/** The signed-in payer's invoices and payment method (#9215, #9214's confirmation link). */
export const MyBillingPanel = function MyBillingPanel(): JSX.Element {
  const billing = useMyBilling()
  const updateMethod = useStartPaymentMethodUpdate()
  const pay = usePayInvoice()
  const [error, setError] = useState<string | null>(null)

  function open(page: HostedPageDto): void {
    if (!goToCheckout(page.url)) {
      setError(copy.actionFailed)
    }
  }

  if (billing.isPending) {
    return <LoadingState message={copy.heading} />
  }
  if (billing.isError || billing.data === undefined) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void billing.refetch()}
      />
    )
  }
  const mine = billing.data
  if (mine.payerId === undefined || mine.payerId === null) {
    return <p className="text-sm text-fg-muted">{copy.nobody}</p>
  }

  return (
    <section className="space-y-6" data-testid={BillingTestIds.MY_BILLING}>
      {error !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <div className="space-y-2">
        <h2 className="text-lg font-semibold text-fg">{copy.method}</h2>
        <p className="text-sm text-fg" data-testid={BillingTestIds.MY_METHOD}>
          {mine.paymentMethod
            ? methodLabel(mine.paymentMethod)
            : copy.methodNone}
        </p>
        <Button
          type="button"
          variant="outline"
          disabled={updateMethod.isPending}
          onClick={() =>
            updateMethod.mutate(undefined, {
              onSuccess: open,
              onError: () => setError(copy.actionFailed),
            })
          }
          data-testid={BillingTestIds.UPDATE_METHOD}
        >
          {updateMethod.isPending ? copy.updating : copy.updateMethod}
        </Button>
      </div>
      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-fg">
          {copy.invoicesHeading}
        </h2>
        {mine.invoices.length === 0 && (
          <p className="text-sm text-fg-muted">{copy.noInvoices}</p>
        )}
        {mine.invoices.map(invoice => (
          <InvoiceCard
            key={invoice.id}
            invoice={invoice}
            dataTestId={BillingTestIds.INVOICE}
          >
            {PAYABLE.includes(invoice.status) && (
              <Button
                type="button"
                disabled={pay.isPending}
                onClick={() =>
                  pay.mutate(invoice.id, {
                    onSuccess: open,
                    onError: () => setError(copy.actionFailed),
                  })
                }
                data-testid={BillingTestIds.PAY_NOW}
              >
                {pay.isPending ? copy.paying : copy.payNow}
              </Button>
            )}
          </InvoiceCard>
        ))}
      </div>
    </section>
  )
}
