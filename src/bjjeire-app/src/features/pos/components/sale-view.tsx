import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { PosTestIds } from '@/constants/posDataTestIds'
import type { PosReaderDto, SaleDto } from '@/types/pos'
import {
  useCancelSale,
  usePayCard,
  usePayCash,
  useSale,
  useSendReceipt,
} from '../hooks/usePos'
import {
  fill,
  formatAmount,
  formatRate,
  problemType,
} from '../utils/pos-format'

const copy = uiContent.pos.sale
const ALERT = 'text-sm text-danger-600 dark:text-danger-400'

function status(sale: SaleDto, readers: PosReaderDto[]): string | null {
  switch (sale.state) {
    case 'awaitingReader':
      return fill(copy.waiting, {
        reader:
          readers.find(reader => reader.id === sale.readerId)?.label ?? '',
      })
    case 'completed':
      return fill(copy.completed, {
        method: copy.methods[sale.method ?? ''] ?? '',
      })
    case 'cancelled':
      return copy.cancelled
    default:
      return sale.failureCode
        ? fill(copy.declined, { reason: sale.failureCode })
        : null
  }
}

interface SaleViewProps {
  started: SaleDto
  readers: PosReaderDto[]
  onDone: () => void
}

/** The sale's lines, tax and total; cash or the reader; cancel; and the receipt (#9250, #9252). */
export const SaleView = function SaleView({
  started,
  readers,
  onDone,
}: SaleViewProps): JSX.Element {
  const read = useSale(started.id)
  const sale = read.data ?? started
  const cash = usePayCash()
  const card = usePayCard()
  const cancel = useCancelSale()
  const receipt = useSendReceipt()
  const [chosenReader, setChosenReader] = useState('')
  const readerId = readers.some(reader => reader.id === chosenReader)
    ? chosenReader
    : (readers[0]?.id ?? '')
  const [email, setEmail] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [sent, setSent] = useState(false)
  const busy = cash.isPending || card.isPending || cancel.isPending
  const shown = status(sale, readers)

  function failed(error: unknown): void {
    setMessage(
      problemType(error) === 'urn:bjjeire:conflict'
        ? copy.tooLate
        : copy.payFailed
    )
  }

  return (
    <section
      className="space-y-4 rounded-lg border bg-surface-solid p-4 shadow-card"
      data-testid={PosTestIds.SALE}
    >
      <h2 className="text-lg font-semibold text-fg">
        {sale.memberName
          ? `${copy.heading} · ${sale.memberName}`
          : copy.heading}
      </h2>
      <ul className="divide-y">
        {sale.lines.map(line => (
          <li
            key={`${line.kind}:${line.refId}:${line.sizeId ?? ''}`}
            className="flex justify-between gap-3 py-2 text-sm text-fg"
          >
            <span>
              {line.quantity} × {line.description}
            </span>
            <span className="text-fg-muted">
              {formatAmount(line.amount, sale.currency)} ·{' '}
              {fill(copy.lineTax, { rate: formatRate(line.taxRate) })}
            </span>
          </li>
        ))}
      </ul>
      <p className="text-sm text-fg-muted">
        {fill(copy.tax, { amount: formatAmount(sale.taxTotal, sale.currency) })}
      </p>
      <p
        className="text-xl font-bold text-fg"
        data-testid={PosTestIds.SALE_TOTAL}
      >
        {fill(copy.total, { amount: formatAmount(sale.total, sale.currency) })}
      </p>
      {shown !== null && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={PosTestIds.SALE_STATUS}
        >
          {shown}
        </p>
      )}
      {sale.state === 'open' && (
        <div className="space-y-3">
          {readers.length === 0 ? (
            <p className="text-sm text-fg-subtle">{copy.noReader}</p>
          ) : (
            readers.length > 1 && (
              <SelectField
                id="pos-reader"
                label={copy.reader}
                value={readerId}
                onChange={setChosenReader}
                options={readers.map(reader => ({
                  value: reader.id,
                  label: reader.label,
                }))}
                placeholder={copy.readerPlaceholder}
              />
            )
          )}
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              disabled={busy}
              onClick={() => {
                setMessage(null)
                cash.mutate(sale.id, { onError: failed })
              }}
              data-testid={PosTestIds.CASH}
            >
              {copy.cash}
            </Button>
            {readers.length > 0 && (
              <Button
                type="button"
                variant="outline"
                disabled={busy || readerId === ''}
                onClick={() => {
                  setMessage(null)
                  card.mutate(
                    { saleId: sale.id, readerId },
                    { onError: failed }
                  )
                }}
                data-testid={PosTestIds.CARD}
              >
                {copy.card}
              </Button>
            )}
          </div>
        </div>
      )}
      {(sale.state === 'open' || sale.state === 'awaitingReader') && (
        <Button
          type="button"
          variant="ghost"
          disabled={busy}
          onClick={() => {
            setMessage(null)
            cancel.mutate(sale.id, { onError: failed })
          }}
          data-testid={PosTestIds.CANCEL}
        >
          {copy.cancel}
        </Button>
      )}
      {sale.state === 'completed' && (
        <form
          className="space-y-3"
          data-testid={PosTestIds.RECEIPT}
          onSubmit={event => {
            event.preventDefault()
            setMessage(null)
            receipt.mutate(
              {
                saleId: sale.id,
                command: { email: email.trim() === '' ? null : email.trim() },
              },
              {
                onSuccess: () => setSent(true),
                onError: () => setMessage(copy.receiptFailed),
              }
            )
          }}
        >
          <FormField
            id="pos-receipt-email"
            label={copy.receiptEmail}
            hint={copy.receiptHint}
            type="email"
            value={email}
            onChange={setEmail}
          />
          <Button type="submit" variant="outline" disabled={receipt.isPending}>
            {copy.sendReceipt}
          </Button>
          {sent && (
            <p role="status" className="text-sm text-fg">
              {copy.receiptSent}
            </p>
          )}
        </form>
      )}
      {message !== null && (
        <p role="alert" className={ALERT}>
          {message}
        </p>
      )}
      {(sale.state === 'completed' || sale.state === 'cancelled') && (
        <Button type="button" onClick={onDone} data-testid={PosTestIds.NEXT}>
          {copy.next}
        </Button>
      )}
    </section>
  )
}
