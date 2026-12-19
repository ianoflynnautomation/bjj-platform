import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { PosTestIds } from '@/constants/posDataTestIds'
import type { TillDayDto } from '@/types/pos'
import { useCloseTillDay, useTillDay } from '../hooks/usePos'
import { fill, formatAmount, parseAmount } from '../utils/pos-format'

const copy = uiContent.pos.close
const ALERT = 'text-sm text-danger-600 dark:text-danger-400'

function difference(day: TillDayDto): string {
  const amount = day.difference ?? 0
  if (amount === 0) {
    return copy.even
  }
  const word = amount < 0 ? copy.short : copy.over
  return fill(copy.closed, {
    amount: `${formatAmount(Math.abs(amount), day.currency)} ${word}`,
  })
}

interface FiguresProps {
  day: TillDayDto
}

const Figures = function Figures({ day }: FiguresProps): JSX.Element {
  const rows: [string, number][] = [
    [copy.card, day.cardTotal],
    [copy.cash, day.cashTotal],
    [copy.refunds, day.refunds],
    [copy.expected, day.expectedCash],
  ]
  return (
    <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
      {rows.map(([label, amount]) => (
        <div key={label} className="contents">
          <dt className="text-fg-muted">{label}</dt>
          <dd className="text-right text-fg">
            {formatAmount(amount, day.currency)}
          </dd>
        </div>
      ))}
    </dl>
  )
}

interface CloseTillProps {
  locationId: string
  /** Read again when a sale changes, so the figures stay current. */
  canClose: boolean
}

/** The day's card and cash totals, refunds and the cash difference (#9253). */
export const CloseTill = function CloseTill({
  locationId,
  canClose,
}: CloseTillProps): JSX.Element | null {
  const read = useTillDay(locationId, canClose)
  const close = useCloseTillDay()
  const [float, setFloat] = useState('')
  const [counted, setCounted] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const day = read.data
  if (!canClose || day === undefined) {
    return null
  }

  function submit(open: TillDayDto): void {
    const openingFloat = parseAmount(float)
    const cashCounted = parseAmount(counted)
    if (openingFloat === null || cashCounted === null) {
      setMessage(copy.invalid)
      return
    }
    setMessage(null)
    close.mutate(
      {
        id: open.id ?? '',
        command: { openingFloat, cashCounted, version: open.version },
      },
      { onError: () => setMessage(copy.failed) }
    )
  }

  return (
    <section
      className="space-y-4 rounded-lg border bg-surface-solid p-4 shadow-card"
      data-testid={PosTestIds.CLOSE}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {day.id ? (
        <>
          <p className="text-sm text-fg-muted">
            {fill(copy.sales, { count: String(day.salesCount) })}
          </p>
          <Figures day={day} />
        </>
      ) : (
        <p className="text-sm text-fg-muted">{copy.notOpened}</p>
      )}
      {day.state === 'closed' && (
        <p
          role="status"
          className="text-sm font-semibold text-fg"
          data-testid={PosTestIds.CLOSE_RESULT}
        >
          {difference(day)}
        </p>
      )}
      {day.id && day.state === 'open' && day.pendingSales > 0 && (
        <p className="text-sm text-fg-subtle">{copy.pending}</p>
      )}
      {day.id && day.state === 'open' && day.pendingSales === 0 && (
        <form
          className="grid gap-3 sm:grid-cols-2"
          onSubmit={event => {
            event.preventDefault()
            submit(day)
          }}
        >
          <FormField
            id="pos-float"
            label={copy.float}
            hint={fill(copy.amountHint, { currency: day.currency })}
            inputMode="decimal"
            value={float}
            onChange={setFloat}
          />
          <FormField
            id="pos-counted"
            label={copy.counted}
            hint={fill(copy.amountHint, { currency: day.currency })}
            inputMode="decimal"
            value={counted}
            onChange={setCounted}
          />
          <Button
            type="submit"
            className="sm:col-span-2"
            disabled={close.isPending}
            data-testid={PosTestIds.CLOSE_SUBMIT}
          >
            {close.isPending ? copy.closing : copy.submit}
          </Button>
        </form>
      )}
      {message !== null && (
        <p role="alert" className={ALERT}>
          {message}
        </p>
      )}
    </section>
  )
}
