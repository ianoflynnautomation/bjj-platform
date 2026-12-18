import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { useRefund } from '../hooks/useBilling'
import { problemCode } from '../utils/billing-format'

const copy = uiContent.billing.history

interface RefundFormProps {
  memberId: string
  paymentId: string
}

/** A full or partial refund of one payment (#9215). Owners and managers only. */
export const RefundForm = function RefundForm({
  memberId,
  paymentId,
}: RefundFormProps): JSX.Element {
  const refund = useRefund(memberId)
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [done, setDone] = useState(false)

  function submit(): void {
    const parsed = Number(amount)
    if (!Number.isInteger(parsed) || parsed <= 0) {
      setMessage(copy.refundInvalid)
      return
    }
    setMessage(null)
    refund.mutate(
      {
        paymentId,
        command: {
          amount: parsed,
          ...(reason.trim() === '' ? {} : { reason: reason.trim() }),
        },
      },
      {
        onSuccess: () => setDone(true),
        onError: failure =>
          setMessage(
            problemCode(failure) === 'REFUND_TOO_LARGE'
              ? copy.refundTooLarge
              : copy.refundFailed
          ),
      }
    )
  }

  if (done) {
    return (
      <p
        role="status"
        className="text-sm text-fg"
        data-testid={BillingTestIds.REFUND_DONE}
      >
        {copy.refundDone}
      </p>
    )
  }
  return (
    <div className="space-y-3">
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      <FormField
        id={`refund-amount-${paymentId}`}
        label={copy.refundAmount}
        value={amount}
        onChange={setAmount}
        inputMode="numeric"
      />
      <FormField
        id={`refund-reason-${paymentId}`}
        label={copy.refundReason}
        value={reason}
        onChange={setReason}
      />
      <Button
        type="button"
        size="sm"
        onClick={submit}
        disabled={refund.isPending}
        data-testid={BillingTestIds.REFUND_SUBMIT}
      >
        {refund.isPending ? copy.refunding : copy.refundSubmit}
      </Button>
    </div>
  )
}
