import { useState, type JSX } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { formatPrice } from '@/features/merch/utils/merch-format'
import type { AdminOrderDto } from '@/types/orders'
import { dispatchOrder, refundOrder } from '../api/merch-admin-api'
import { problemMessage } from '../utils/problem-message'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'

const { orders: copy } = uiContent.merchAdmin

interface OrderRowActionsProps {
  order: AdminOrderDto
  /** The order as stored after an action, with a message for the organiser. */
  onSaved: (order: AdminOrderDto, notice: string) => void
  onError: (message: string) => void
}

/**
 * Dispatch a paid order with an optional tracking reference (#6019), or cancel it with a full refund after a warning,
 * a stronger one once the goods have left (#6020). A refund Stripe could not complete can be retried (#6021).
 */
export const OrderRowActions = function OrderRowActions({
  order,
  onSaved,
  onError,
}: OrderRowActionsProps): JSX.Element | null {
  const [tracking, setTracking] = useState('')

  const dispatch = useMutation({
    mutationFn: () =>
      dispatchOrder(order.id, {
        trackingReference: tracking.trim() === '' ? null : tracking.trim(),
      }),
    onSuccess: saved => {
      setTracking('')
      onSaved(saved, copy.dispatched(order.number))
    },
    onError: failure => onError(problemMessage(failure)),
  })

  const refund = useMutation({
    mutationFn: (confirmDispatched: boolean) =>
      refundOrder(order.id, { confirmDispatched }),
    onSuccess: saved => onSaved(saved, copy.refunded(order.number)),
    onError: failure => onError(problemMessage(failure)),
  })

  const busy = dispatch.isPending || refund.isPending
  // Front desk dispatches but cannot refund (FR-001a, #9103).
  const mayRefund = mayUse(useStaff(), 'refunds')
  const refundFailed = mayRefund && order.refund?.status === 'FAILED'
  // A desk sale is refunded through the gym's billing, not the shop (spec 010 slice S9).
  const canRefund =
    mayRefund &&
    order.channel !== 'POS' &&
    (order.status === 'CONFIRMED' || order.status === 'DISPATCHED')

  function askRefund(): void {
    const dispatched = order.status === 'DISPATCHED'
    // Whoever may refund is sent the total (#9107).
    const amount = formatPrice(order.totalCents ?? 0, order.currency)
    const warning = dispatched
      ? copy.refundDispatchedConfirm(order.number, amount)
      : copy.refundConfirm(order.number, amount)
    if (window.confirm(warning)) {
      refund.mutate(dispatched)
    }
  }

  const canDispatch = order.status === 'CONFIRMED'

  if (!canDispatch && !canRefund && !refundFailed) {
    return null
  }

  return (
    <div className="flex flex-col gap-2">
      {canDispatch && (
        <div className="flex flex-col gap-1">
          <label
            htmlFor={`tracking-${order.id}`}
            className="text-xs font-semibold text-fg-muted"
          >
            {copy.trackingLabel(order.number)}
          </label>
          <input
            id={`tracking-${order.id}`}
            value={tracking}
            maxLength={100}
            onChange={event => setTracking(event.target.value)}
            disabled={busy}
            aria-describedby={`tracking-${order.id}-hint`}
            className="w-48 rounded-lg border border-border-strong bg-surface-solid px-2 py-1 text-sm text-fg focus:outline-none focus:ring-2 focus:ring-ring-focus"
          />
          <span
            id={`tracking-${order.id}-hint`}
            className="text-xs text-fg-subtle"
          >
            {copy.trackingHint}
          </span>
          <Button size="sm" disabled={busy} onClick={() => dispatch.mutate()}>
            {dispatch.isPending ? copy.dispatching : copy.dispatch}
          </Button>
        </div>
      )}
      {canRefund && (
        <Button size="sm" variant="outline" disabled={busy} onClick={askRefund}>
          {refund.isPending ? copy.refunding : copy.refund}
        </Button>
      )}
      {refundFailed && (
        <Button
          size="sm"
          variant="outline"
          disabled={busy}
          onClick={() => refund.mutate(true)}
        >
          {refund.isPending ? copy.refunding : copy.retryRefund}
        </Button>
      )}
    </div>
  )
}
