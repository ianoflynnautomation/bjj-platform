import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import type { BillingSettingsDto } from '@/types/billing'
import { useBillingSettings, useSaveBillingSettings } from '../hooks/useBilling'
import { methodLabel, parseRetryDays } from '../utils/billing-format'

const copy = uiContent.billing.admin
const METHODS = [
  'card',
  'wallet',
  'sepaDebit',
  'bacsDebit',
  'achDebit',
] as const

interface SettingsFormProps {
  locationId: string
  settings: BillingSettingsDto
}

const SettingsForm = function SettingsForm({
  locationId,
  settings,
}: SettingsFormProps): JSX.Element {
  const save = useSaveBillingSettings(locationId)
  const [includeTax, setIncludeTax] = useState(settings.pricesIncludeTax)
  const [retryDays, setRetryDays] = useState(settings.retryDays.join(', '))
  const [methods, setMethods] = useState<string[]>(settings.methods)
  const [message, setMessage] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)

  function toggle(method: string): void {
    setMethods(
      methods.includes(method)
        ? methods.filter(other => other !== method)
        : [...methods, method]
    )
  }

  function submit(): void {
    const days = parseRetryDays(retryDays)
    if (days === null || methods.length === 0) {
      setMessage(copy.settingsInvalid)
      setSaved(false)
      return
    }
    setMessage(null)
    save.mutate(
      {
        pricesIncludeTax: includeTax,
        taxRates: settings.taxRates,
        retryDays: days,
        methods,
      },
      {
        onSuccess: () => setSaved(true),
        onError: () => {
          setSaved(false)
          setMessage(copy.settingsFailed)
        },
      }
    )
  }

  return (
    <div className="space-y-4">
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      {saved && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={BillingTestIds.SETTINGS_SAVED}
        >
          {copy.settingsSaved}
        </p>
      )}
      <label className="flex items-center gap-2 text-sm text-fg">
        <input
          type="checkbox"
          checked={includeTax}
          onChange={() => setIncludeTax(!includeTax)}
        />
        {copy.pricesIncludeTax}
      </label>
      <FormField
        id="billing-retry-days"
        label={copy.retryDays}
        hint={copy.retryDaysHint}
        value={retryDays}
        onChange={setRetryDays}
      />
      <fieldset className="space-y-2">
        <legend className="text-sm font-semibold text-fg-muted">
          {copy.methodsLabel}
        </legend>
        {METHODS.map(method => (
          <label
            key={method}
            className="flex items-center gap-2 text-sm text-fg"
          >
            <input
              type="checkbox"
              checked={methods.includes(method)}
              onChange={() => toggle(method)}
            />
            {methodLabel(method)}
          </label>
        ))}
      </fieldset>
      <Button
        type="button"
        onClick={submit}
        disabled={save.isPending}
        data-testid={BillingTestIds.SETTINGS_SAVE}
      >
        {save.isPending ? copy.settingsSaving : copy.settingsSave}
      </Button>
    </div>
  )
}

interface BillingSettingsPanelProps {
  locationId: string
}

/** One location's tax, retry and payment method rules (T108). The owner's. */
export const BillingSettingsPanel = function BillingSettingsPanel({
  locationId,
}: BillingSettingsPanelProps): JSX.Element {
  const settings = useBillingSettings(locationId, true)
  return (
    <section className="space-y-4" data-testid={BillingTestIds.SETTINGS}>
      <h2 className="text-xl font-bold text-fg">{copy.settingsHeading}</h2>
      {settings.isPending && <LoadingState message={copy.settingsHeading} />}
      {settings.isError && (
        <ErrorState
          message={copy.settingsLoadFailed}
          onRetry={() => void settings.refetch()}
        />
      )}
      {settings.data !== undefined && (
        <SettingsForm
          key={locationId}
          locationId={locationId}
          settings={settings.data}
        />
      )}
    </section>
  )
}
