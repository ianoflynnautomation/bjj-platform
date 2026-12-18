import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { useBillingHistory } from '../hooks/useBilling'
import { formatAmount, formatDay, methodLabel } from '../utils/billing-format'
import { InvoiceCard } from './invoice-card'
import { RefundForm } from './refund-form'

const copy = uiContent.billing.history

interface BillingHistoryPanelProps {
  memberId: string
  /** Whether this staff member may refund: owners and managers. */
  mayRefund: boolean
}

/** Every invoice, charge attempt, payment and refund for one member (#9215). */
export const BillingHistoryPanel = function BillingHistoryPanel({
  memberId,
  mayRefund,
}: BillingHistoryPanelProps): JSX.Element {
  const history = useBillingHistory(memberId, true)
  const [refunding, setRefunding] = useState<string | null>(null)

  if (history.isPending) {
    return <LoadingState message={copy.heading} />
  }
  if (history.isError || history.data === undefined) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void history.refetch()}
      />
    )
  }
  const { invoices, payments, refunds } = history.data
  return (
    <section className="space-y-4" data-testid={BillingTestIds.HISTORY}>
      <h2 className="text-xl font-bold text-fg">{copy.heading}</h2>
      {invoices.length === 0 && payments.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {invoices.map(invoice => (
        <InvoiceCard
          key={invoice.id}
          invoice={invoice}
          dataTestId={BillingTestIds.INVOICE}
        />
      ))}
      {payments.length > 0 && (
        <div className="space-y-2">
          <h3 className="text-base font-semibold text-fg">
            {copy.paymentsHeading}
          </h3>
          <ul aria-label={copy.paymentsHeading} className="space-y-3">
            {payments.map(payment => (
              <li
                key={payment.id}
                className="space-y-2"
                data-testid={BillingTestIds.PAYMENT_ROW}
              >
                <p className="text-sm text-fg">
                  {payment.at ? `${formatDay(payment.at.slice(0, 10))}: ` : ''}
                  {copy.payment
                    .replace(
                      '{amount}',
                      formatAmount(payment.amount, payment.currency)
                    )
                    .replace('{method}', methodLabel(payment.method))}{' '}
                  <span className="text-fg-muted">
                    ({copy.paymentStatus[payment.status] ?? payment.status})
                  </span>
                </p>
                {mayRefund &&
                  payment.status === 'succeeded' &&
                  refunding !== payment.id && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => setRefunding(payment.id)}
                      data-testid={BillingTestIds.REFUND_OPEN}
                    >
                      {copy.refund}
                    </Button>
                  )}
                {mayRefund && refunding === payment.id && (
                  <RefundForm memberId={memberId} paymentId={payment.id} />
                )}
              </li>
            ))}
          </ul>
        </div>
      )}
      {refunds.length > 0 && (
        <div className="space-y-2">
          <h3 className="text-base font-semibold text-fg">
            {copy.refundsHeading}
          </h3>
          <ul aria-label={copy.refundsHeading} className="space-y-1">
            {refunds.map(refund => (
              <li
                key={refund.id}
                className="text-sm text-fg"
                data-testid={BillingTestIds.REFUND_ROW}
              >
                {copy.refundRow
                  .replace(
                    '{amount}',
                    formatAmount(refund.amount, refund.currency)
                  )
                  .replace(
                    '{status}',
                    copy.paymentStatus[refund.status] ?? refund.status
                  )}
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  )
}
