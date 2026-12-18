import { useState, type JSX } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { featureLocationsQueryOptions } from '@/features/feature-flags'
import { goToCheckout } from '@/lib/checkout-redirect'
import type { JoinMember, PublicPlanDto } from '@/types/billing'
import { useJoin, usePublicPlans } from '../hooks/useBilling'
import { formatAmount, problemCode } from '../utils/billing-format'
import { joinPrice, WAIVER_VERSION } from '../utils/join-plan'

const copy = uiContent.billing.join

interface Child {
  key: number
  name: string
  dateOfBirth: string
}

interface JoinFormProps {
  /** The location the gym's join link names, if any. */
  linkedLocationId: string | null
}

function priceText(
  plan: PublicPlanDto,
  amount: number,
  currency: string
): string {
  const money = formatAmount(amount, currency)
  const period =
    plan.period === undefined ? undefined : copy.periods[plan.period]
  return period === undefined
    ? copy.oneOff.replace('{amount}', money)
    : copy.price.replace('{amount}', money).replace('{period}', period)
}

/** Joining online with Billing on (#9211), for a family under one payer (#9212), with a discount code (#9213). */
export const JoinForm = function JoinForm({
  linkedLocationId,
}: JoinFormProps): JSX.Element {
  const plans = usePublicPlans()
  const locations = useQuery(featureLocationsQueryOptions())
  const joining = useJoin()
  const [planId, setPlanId] = useState('')
  const [payerName, setPayerName] = useState('')
  const [payerEmail, setPayerEmail] = useState('')
  const [trainSelf, setTrainSelf] = useState(true)
  const [children, setChildren] = useState<Child[]>([])
  const [nextKey, setNextKey] = useState(1)
  const [discountCode, setDiscountCode] = useState('')
  const [signedBy, setSignedBy] = useState('')
  const [error, setError] = useState<string | null>(null)

  if (plans.isPending || locations.isPending) {
    return <LoadingState message={copy.loading} />
  }
  if (plans.isError || plans.data === undefined) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void plans.refetch()}
      />
    )
  }
  const billingOn = (locationId: string): boolean =>
    locations.data?.[locationId]?.Billing === true
  const joinable = plans.data.data
    .map(plan => ({
      plan,
      price: joinPrice(plan, linkedLocationId, billingOn),
    }))
    .filter(
      (
        entry
      ): entry is {
        plan: PublicPlanDto
        price: NonNullable<typeof entry.price>
      } => entry.price !== null
    )
  if (joinable.length === 0) {
    return <p className="text-sm text-fg-muted">{copy.noPlans}</p>
  }
  const chosen = joinable.find(entry => entry.plan.id === planId)

  function addChild(): void {
    setChildren([...children, { key: nextKey, name: '', dateOfBirth: '' }])
    setNextKey(nextKey + 1)
  }

  function updateChild(key: number, change: Partial<Child>): void {
    setChildren(
      children.map(child =>
        child.key === key ? { ...child, ...change } : child
      )
    )
  }

  function submit(): void {
    const members: JoinMember[] = [
      ...(trainSelf ? [{ name: payerName.trim(), self: true }] : []),
      ...children.map(child => ({
        name: child.name.trim(),
        dateOfBirth: child.dateOfBirth,
        self: false,
      })),
    ]
    if (
      chosen === undefined ||
      payerName.trim() === '' ||
      payerEmail.trim() === '' ||
      members.length === 0 ||
      signedBy.trim() === ''
    ) {
      setError(copy.invalid)
      return
    }
    if (
      children.some(
        child => child.name.trim() === '' || child.dateOfBirth === ''
      )
    ) {
      setError(copy.childInvalid)
      return
    }
    setError(null)
    const code = discountCode.trim()
    joining.mutate(
      {
        locationId: chosen.price.locationId,
        planId: chosen.plan.id,
        payer: { name: payerName.trim(), email: payerEmail.trim() },
        members,
        waiver: { version: WAIVER_VERSION, signedBy: signedBy.trim() },
        ...(code === '' ? {} : { discountCode: code }),
      },
      {
        onSuccess: joined => {
          if (!goToCheckout(joined.setupUrl)) {
            setError(copy.redirectFailed)
          }
        },
        onError: failure => {
          const reason = problemCode(failure)
          setError(
            (reason === undefined ? undefined : copy.errors[reason]) ??
              copy.failed
          )
        },
      }
    )
  }

  return (
    <form
      className="space-y-6"
      data-testid={BillingTestIds.JOIN_FORM}
      onSubmit={event => {
        event.preventDefault()
        submit()
      }}
      noValidate
    >
      {error !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <div className="space-y-2">
        <SelectField
          id="join-plan"
          label={copy.plan}
          value={planId}
          onChange={setPlanId}
          options={joinable.map(({ plan, price }) => ({
            value: plan.id,
            label: `${plan.name}: ${priceText(plan, price.amount, price.currency)}`,
          }))}
          placeholder={copy.planPlaceholder}
          dataTestId={BillingTestIds.JOIN_PLAN}
        />
        {chosen?.plan.signUpFee !== undefined && chosen.plan.signUpFee > 0 && (
          <p className="text-sm text-fg-subtle">
            {copy.signUpFee.replace(
              '{amount}',
              formatAmount(chosen.plan.signUpFee, chosen.price.currency)
            )}
          </p>
        )}
      </div>
      <fieldset className="space-y-4">
        <legend className="text-lg font-semibold text-fg">
          {copy.payerHeading}
        </legend>
        <FormField
          id="join-payer-name"
          label={copy.payerName}
          value={payerName}
          onChange={setPayerName}
        />
        <FormField
          id="join-payer-email"
          label={copy.payerEmail}
          value={payerEmail}
          onChange={setPayerEmail}
          type="email"
        />
        <label className="flex items-center gap-2 text-sm text-fg">
          <input
            type="checkbox"
            checked={trainSelf}
            onChange={() => setTrainSelf(!trainSelf)}
            data-testid={BillingTestIds.JOIN_SELF}
          />
          {copy.trainSelf}
        </label>
      </fieldset>
      <fieldset className="space-y-4">
        <legend className="text-lg font-semibold text-fg">
          {copy.childrenHeading}
        </legend>
        <p className="text-sm text-fg-subtle">{copy.childrenHint}</p>
        {children.map((child, index) => (
          <div
            key={child.key}
            className="space-y-3 rounded-xl p-4 ring-1 ring-hairline"
            data-testid={BillingTestIds.JOIN_CHILD}
          >
            <FormField
              id={`join-child-name-${child.key}`}
              label={copy.childName}
              value={child.name}
              onChange={name => updateChild(child.key, { name })}
            />
            <FormField
              id={`join-child-dob-${child.key}`}
              label={copy.childDob}
              value={child.dateOfBirth}
              onChange={dateOfBirth => updateChild(child.key, { dateOfBirth })}
              type="date"
            />
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() =>
                setChildren(children.filter(other => other.key !== child.key))
              }
            >
              {copy.removeChild.replace(
                '{name}',
                child.name.trim() === ''
                  ? `${copy.unnamedChild} (${index + 1})`
                  : child.name
              )}
            </Button>
          </div>
        ))}
        <Button
          type="button"
          variant="outline"
          onClick={addChild}
          disabled={children.length >= 6}
          data-testid={BillingTestIds.JOIN_ADD_CHILD}
        >
          {copy.addChild}
        </Button>
      </fieldset>
      <FormField
        id="join-discount"
        label={copy.discountCode}
        hint={copy.discountHint}
        value={discountCode}
        onChange={setDiscountCode}
      />
      <fieldset className="space-y-3">
        <legend className="text-lg font-semibold text-fg">
          {copy.waiverHeading}
        </legend>
        <p className="text-sm text-fg">{copy.waiverText}</p>
        <FormField
          id="join-waiver-signed-by"
          label={copy.waiverSignedBy}
          value={signedBy}
          onChange={setSignedBy}
        />
      </fieldset>
      <Button
        type="submit"
        disabled={joining.isPending}
        data-testid={BillingTestIds.JOIN_SUBMIT}
      >
        {joining.isPending ? copy.submitting : copy.submit}
      </Button>
    </form>
  )
}
