import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import type { DiscountDto } from '@/types/billing'
import { useCreateDiscount, useDiscounts } from '../hooks/useBilling'
import { problemCode } from '../utils/billing-format'

const copy = uiContent.billing.admin

const KINDS = [
  { value: 'percent', label: copy.kinds.percent },
  { value: 'amount', label: copy.kinds.amount },
] as const

function describe(discount: DiscountDto): string {
  const value =
    discount.kind === 'percent'
      ? copy.percentValue.replace('{value}', String(discount.value / 100))
      : copy.amountValue.replace(
          '{value}',
          new Intl.NumberFormat('en-IE', { minimumFractionDigits: 2 }).format(
            discount.value / 100
          )
        )
  const periods =
    discount.periods === undefined || discount.periods === null
      ? ''
      : `, ${copy.forPeriods.replace('{count}', String(discount.periods))}`
  return `${value}${periods}`
}

/** Discounts and their codes (#9213). Owners and managers. */
export const DiscountsPanel = function DiscountsPanel(): JSX.Element {
  const discounts = useDiscounts(true)
  const create = useCreateDiscount()
  const [name, setName] = useState('')
  const [code, setCode] = useState('')
  const [kind, setKind] = useState<string>('percent')
  const [value, setValue] = useState('')
  const [periods, setPeriods] = useState('')
  const [error, setError] = useState<string | null>(null)

  function submit(): void {
    const parsed = Number(value)
    const forPeriods = periods.trim() === '' ? undefined : Number(periods)
    if (
      name.trim() === '' ||
      !Number.isFinite(parsed) ||
      parsed <= 0 ||
      (forPeriods !== undefined &&
        (!Number.isInteger(forPeriods) || forPeriods <= 0))
    ) {
      setError(copy.discountInvalid)
      return
    }
    setError(null)
    create.mutate(
      {
        name: name.trim(),
        ...(code.trim() === '' ? {} : { code: code.trim() }),
        kind: kind === 'amount' ? 'amount' : 'percent',
        // A percentage is stored in basis points.
        value:
          kind === 'amount' ? Math.round(parsed) : Math.round(parsed * 100),
        ...(forPeriods === undefined ? {} : { periods: forPeriods }),
        planIds: [],
        active: true,
      },
      {
        onSuccess: () => {
          setName('')
          setCode('')
          setValue('')
          setPeriods('')
        },
        onError: failure =>
          setError(
            problemCode(failure) === 'DISCOUNT_CODE_TAKEN'
              ? copy.discountCodeTaken
              : copy.discountFailed
          ),
      }
    )
  }

  return (
    <section className="space-y-4">
      <h2 className="text-xl font-bold text-fg">{copy.discountsHeading}</h2>
      {discounts.isPending && <LoadingState message={copy.discountsHeading} />}
      {discounts.isError && (
        <ErrorState
          message={copy.discountsLoadFailed}
          onRetry={() => void discounts.refetch()}
        />
      )}
      {discounts.data?.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.noDiscounts}</p>
      )}
      {discounts.data !== undefined && discounts.data.length > 0 && (
        <ul aria-label={copy.discountsHeading} className="space-y-2">
          {discounts.data.map(discount => (
            <li
              key={discount.id}
              className="rounded-lg p-3 text-sm text-fg ring-1 ring-hairline"
              data-testid={BillingTestIds.DISCOUNT_ROW}
            >
              <span className="font-semibold">{discount.name}</span>
              {discount.code ? ` (${discount.code})` : ''}: {describe(discount)}
            </li>
          ))}
        </ul>
      )}
      <div className="space-y-3">
        {error !== null && (
          <p
            role="alert"
            className="text-sm text-danger-600 dark:text-danger-400"
          >
            {error}
          </p>
        )}
        <FormField
          id="discount-name"
          label={copy.discountName}
          value={name}
          onChange={setName}
        />
        <FormField
          id="discount-code"
          label={copy.discountCode}
          hint={copy.discountCodeHint}
          value={code}
          onChange={setCode}
        />
        <SelectField
          id="discount-kind"
          label={copy.discountKind}
          value={kind}
          onChange={setKind}
          options={KINDS}
          placeholder={copy.discountKind}
        />
        <FormField
          id="discount-value"
          label={copy.discountValue}
          hint={copy.discountValueHint}
          value={value}
          onChange={setValue}
          inputMode="decimal"
        />
        <FormField
          id="discount-periods"
          label={copy.discountPeriods}
          hint={copy.discountPeriodsHint}
          value={periods}
          onChange={setPeriods}
          inputMode="numeric"
        />
        <Button
          type="button"
          onClick={submit}
          disabled={create.isPending}
          data-testid={BillingTestIds.DISCOUNT_SAVE}
        >
          {create.isPending ? copy.discountSaving : copy.discountSave}
        </Button>
      </div>
    </section>
  )
}
