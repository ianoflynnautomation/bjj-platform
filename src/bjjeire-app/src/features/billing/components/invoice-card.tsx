import type { JSX, ReactNode } from 'react'
import { uiContent } from '@/config/ui-content'
import type { InvoiceDto } from '@/types/billing'
import {
  amountBeforeDiscounts,
  formatAmount,
  formatDay,
  invoiceStatusLabel,
} from '../utils/billing-format'

const copy = uiContent.billing.invoice

interface InvoiceCardProps {
  invoice: InvoiceDto
  dataTestId: string
  /** What the reader can do with it, such as paying it now. */
  children?: ReactNode
}

/** One invoice: its lines, discounts, total, status and charge attempts. */
export const InvoiceCard = function InvoiceCard({
  invoice,
  dataTestId,
  children,
}: InvoiceCardProps): JSX.Element {
  const money = (minor: number): string => formatAmount(minor, invoice.currency)
  return (
    <article
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={dataTestId}
    >
      <header className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 className="text-base font-semibold text-fg">
          {copy.period.replace('{date}', formatDay(invoice.periodStart))}
        </h3>
        <p className="text-sm font-medium text-fg-muted">
          {invoiceStatusLabel(invoice.status)}
        </p>
      </header>
      <ul className="space-y-1">
        {invoice.lines.map(line => (
          <li
            key={`${line.kind}:${line.refId}`}
            className="flex justify-between gap-4 text-sm text-fg"
          >
            <span>{line.description}</span>
            <span>{money(amountBeforeDiscounts(invoice, line))}</span>
          </li>
        ))}
      </ul>
      {invoice.discounts.length > 0 && (
        <ul className="space-y-1">
          {invoice.discounts.map(discount => (
            <li
              key={`${discount.discountId}:${discount.refId}`}
              className="text-sm text-fg-subtle"
            >
              {copy.discount
                .replace('{name}', discount.name)
                .replace('{amount}', money(discount.amount))}
            </li>
          ))}
        </ul>
      )}
      <p className="flex justify-between gap-4 text-sm font-semibold text-fg">
        <span>{copy.total}</span>
        <span>{money(invoice.total)}</span>
      </p>
      {invoice.taxTotal > 0 && (
        <p className="text-xs text-fg-subtle">
          {copy.tax.replace('{amount}', money(invoice.taxTotal))}
        </p>
      )}
      {invoice.refunded > 0 && (
        <p className="text-sm text-fg-muted">
          {copy.refunded.replace('{amount}', money(invoice.refunded))}
        </p>
      )}
      {invoice.nextAttemptOn !== undefined &&
        invoice.nextAttemptOn !== null && (
          <p className="text-sm text-fg-muted">
            {copy.nextAttempt.replace(
              '{date}',
              formatDay(invoice.nextAttemptOn)
            )}
          </p>
        )}
      {invoice.attempts.length > 0 && (
        <div className="space-y-1">
          <h4 className="text-xs font-semibold text-fg-muted">
            {copy.attempts}
          </h4>
          <ul aria-label={copy.attempts} className="space-y-1">
            {invoice.attempts.map(attempt => (
              <li key={attempt.at} className="text-xs text-fg-subtle">
                {formatDay(attempt.at.slice(0, 10))}:{' '}
                {copy.attemptOutcome[attempt.outcome] ?? attempt.outcome}
                {attempt.failureCode ? ` (${attempt.failureCode})` : ''}
              </li>
            ))}
          </ul>
        </div>
      )}
      {children}
    </article>
  )
}
