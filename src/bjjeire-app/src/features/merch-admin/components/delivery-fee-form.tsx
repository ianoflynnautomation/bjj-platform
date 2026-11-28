import { useState, type JSX, type SyntheticEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { MerchAdminOrderTestIds } from '@/constants/merchDataTestIds'
import type { ShopSettingsDto } from '@/types/orders'
import { getShopSettings, updateShopSettings } from '../api/merch-admin-api'
import { SHOP_SETTINGS_KEY } from '../api/query-keys'
import { problemMessage, problemType } from '../utils/problem-message'
import { priceToCents } from '../utils/product-form'

const { settings: copy, errors } = uiContent.merchAdmin

/** The most a delivery fee may be, in cents (data-model.md § ShopSettings). */
const MAX_FEE_CENTS = 5000

interface DeliveryFeeEditorProps {
  settings: ShopSettingsDto
}

const DeliveryFeeEditor = function DeliveryFeeEditor({
  settings,
}: DeliveryFeeEditorProps): JSX.Element {
  const queryClient = useQueryClient()
  const [fee, setFee] = useState((settings.deliveryFeeCents / 100).toFixed(2))
  const [invalid, setInvalid] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  const save = useMutation({
    mutationFn: (deliveryFeeCents: number) =>
      updateShopSettings({ deliveryFeeCents, version: settings.version }),
    onSuccess: saved => {
      setNotice(copy.saved)
      queryClient.setQueryData(SHOP_SETTINGS_KEY, saved)
    },
    onError: failure =>
      setError(
        problemType(failure) === 'urn:bjjeire:conflict'
          ? errors.staleSettings
          : problemMessage(failure)
      ),
  })

  function handleSubmit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault()
    setNotice(null)
    setError(null)
    const cents = priceToCents(fee)
    if (cents === null || cents < 0 || cents > MAX_FEE_CENTS) {
      setInvalid(copy.feeInvalid)
      return
    }
    setInvalid(null)
    save.mutate(cents)
  }

  return (
    <form noValidate onSubmit={handleSubmit} className="max-w-sm space-y-4">
      <FormField
        id="shop-delivery-fee"
        label={copy.fee}
        value={fee}
        onChange={setFee}
        inputMode="decimal"
        hint={copy.feeHint}
        error={invalid ?? undefined}
      />
      <Button type="submit" disabled={save.isPending}>
        {save.isPending ? copy.saving : copy.save}
      </Button>
      {notice && (
        <p role="status" className="text-sm text-fg-subtle">
          {notice}
        </p>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={MerchAdminOrderTestIds.SETTINGS_ERROR}
        >
          {error}
        </p>
      )}
    </form>
  )
}

/** The flat delivery fee for new orders (FR-017). */
export const DeliveryFeeForm = function DeliveryFeeForm(): JSX.Element {
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: SHOP_SETTINGS_KEY,
    queryFn: getShopSettings,
  })

  let body: JSX.Element
  if (isLoading) {
    body = <LoadingState />
  } else if (error || !data) {
    body = (
      <ErrorState message={copy.loadFailed} onRetry={() => void refetch()} />
    )
  } else {
    // Not keyed: a save keeps its message, and the next save reads the new version from props.
    body = <DeliveryFeeEditor settings={data} />
  }

  return (
    <section
      aria-labelledby="shop-settings-heading"
      className="space-y-4"
      data-testid={MerchAdminOrderTestIds.SETTINGS}
    >
      <h2 id="shop-settings-heading" className="text-xl font-bold text-fg">
        {copy.heading}
      </h2>
      <p className="text-sm text-fg-subtle">{copy.intro}</p>
      {body}
    </section>
  )
}
