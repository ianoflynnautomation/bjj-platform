import { isAxiosError } from 'axios'
import { uiContent } from '@/config/ui-content'
import type { InvoiceDto, InvoiceLineDto } from '@/types/billing'

const copy = uiContent.billing

/** An amount in the currency's minor unit, as the API sends it. */
export function formatAmount(minor: number, currency: string): string {
  return new Intl.NumberFormat('en-IE', {
    style: 'currency',
    currency: currency.toUpperCase(),
  }).format(minor / 100)
}

/** A day as the API sends it (`2026-06-30`), shown in Irish English. */
export function formatDay(day: string): string {
  return new Intl.DateTimeFormat('en-IE', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${day}T00:00:00Z`))
}

/** A line's price before its discounts, which are listed under the lines. Only a membership line takes any. */
export function amountBeforeDiscounts(
  invoice: InvoiceDto,
  line: InvoiceLineDto
): number {
  if (line.kind !== 'membership') {
    return line.amount
  }
  return invoice.discounts
    .filter(discount => discount.refId === line.refId)
    .reduce((sum, discount) => sum + discount.amount, line.amount)
}

/** A payment method's name, or the raw value when it is one this page does not know. */
export function methodLabel(method: string | undefined): string {
  if (method === undefined) {
    return ''
  }
  return copy.methods[method] ?? method
}

export function invoiceStatusLabel(status: string): string {
  return copy.invoice.status[status] ?? status
}

/** The API's machine-readable reason, when it refused with a validation problem or a typed problem. */
export function problemCode(error: unknown): string | undefined {
  if (!isAxiosError(error)) {
    return undefined
  }
  const data = error.response?.data as
    { type?: unknown; errors?: { errorCode?: unknown }[] } | undefined
  const code = data?.errors?.[0]?.errorCode
  if (typeof code === 'string') {
    return code
  }
  if (data?.type === 'urn:bjjeire:payment-account-missing') {
    return 'PAYMENT_ACCOUNT_MISSING'
  }
  return undefined
}

/** `1, 3, 5` as rising whole days from 1 to 30, at most ten; null when it is not. */
export function parseRetryDays(text: string): number[] | null {
  const parts = text
    .split(',')
    .map(part => part.trim())
    .filter(part => part !== '')
  if (parts.length === 0 || parts.length > 10) {
    return null
  }
  const days = parts.map(Number)
  const valid = days.every(
    (day, index) =>
      Number.isInteger(day) &&
      day >= 1 &&
      day <= 30 &&
      (index === 0 || day > days[index - 1])
  )
  return valid ? days : null
}
