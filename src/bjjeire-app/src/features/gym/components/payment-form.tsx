import { useState, type JSX } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import type { RecordPaymentCommand } from '@/types/gym'
import { recordPayment } from '../api/gym-api'

const copy = uiContent.gym.member.payment

const METHODS = [
  { value: 'cash', label: copy.methods.cash },
  { value: 'bankTransfer', label: copy.methods.bankTransfer },
  { value: 'other', label: copy.methods.other },
] as const

interface PaymentFormProps {
  memberId: string
  membershipId: string
}

export const PaymentForm = function PaymentForm({
  memberId,
  membershipId,
}: PaymentFormProps): JSX.Element {
  const [amount, setAmount] = useState('')
  const [paidOn, setPaidOn] = useState('')
  const [method, setMethod] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [recorded, setRecorded] = useState(false)

  const save = useMutation({
    mutationFn: (command: RecordPaymentCommand) =>
      recordPayment(memberId, command),
    onSuccess: () => {
      setRecorded(true)
      setError(null)
    },
    onError: () => setError(copy.failed),
  })

  function submit(): void {
    const parsed = Number(amount)
    const chosen = METHODS.find(option => option.value === method)
    if (
      !Number.isInteger(parsed) ||
      parsed <= 0 ||
      paidOn === '' ||
      chosen === undefined
    ) {
      setError(copy.invalid)
      return
    }
    setError(null)
    save.mutate({
      membershipId,
      amount: parsed,
      paidOn,
      method: chosen.value,
    })
  }

  return (
    <section className="space-y-4" data-testid={GymTestIds.PAYMENT_FORM}>
      <div className="space-y-2">
        <h2 className="text-xl font-bold text-fg">{copy.heading}</h2>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </div>
      {recorded && (
        <p
          className="text-sm text-fg"
          data-testid={GymTestIds.PAYMENT_RECORDED}
          role="status"
        >
          {copy.recorded}
        </p>
      )}
      {error !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <FormField
        id="gym-payment-amount"
        label={copy.amount}
        hint={copy.amountHint}
        value={amount}
        onChange={setAmount}
        inputMode="numeric"
      />
      <FormField
        id="gym-payment-date"
        label={copy.date}
        value={paidOn}
        onChange={setPaidOn}
        type="date"
      />
      <SelectField
        id="gym-payment-method"
        label={copy.method}
        value={method}
        onChange={setMethod}
        options={METHODS}
        placeholder={copy.methodPlaceholder}
        dataTestId={GymTestIds.PAYMENT_METHOD}
      />
      <Button
        type="button"
        onClick={submit}
        disabled={save.isPending}
        data-testid={GymTestIds.PAYMENT_SUBMIT}
      >
        {save.isPending ? copy.recording : copy.submit}
      </Button>
    </section>
  )
}
