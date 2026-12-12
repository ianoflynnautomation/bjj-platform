import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { PaymentsTestIds } from '@/constants/organisationDataTestIds'
import type { PaymentMode, PaymentSettingsDto } from '@/types/organisation'

const copy = uiContent.payments

interface PaymentModeSwitchProps {
  settings: PaymentSettingsDto
  isSaving: boolean
  onSwitch: (mode: PaymentMode) => void
}

/** The open locations that would sell nothing paid into their own accounts (#9123). */
function unconnectedLocations(settings: PaymentSettingsDto): string[] {
  return settings.locations
    .filter(
      payee => payee.locationState === 'OPEN' && payee.state !== 'CONNECTED'
    )
    .map(payee => payee.name)
}

/**
 * Moves new sales to the other accounts, only once the owner confirms it
 * (#9125). Payments already taken stay with the account that received them.
 */
export const PaymentModeSwitch = function PaymentModeSwitch({
  settings,
  isSaving,
  onSwitch,
}: PaymentModeSwitchProps): JSX.Element {
  const [confirmed, setConfirmed] = useState(false)
  const target: PaymentMode =
    settings.mode === 'CENTRAL' ? 'PER_LOCATION' : 'CENTRAL'
  const blocked =
    target === 'PER_LOCATION' ? unconnectedLocations(settings) : []

  return (
    <form
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={PaymentsTestIds.SWITCH_FORM}
      onSubmit={event => {
        event.preventDefault()
        if (confirmed) {
          onSwitch(target)
          setConfirmed(false)
        }
      }}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.switch.heading}</h2>
      <p className="text-sm text-fg">
        {target === 'PER_LOCATION'
          ? copy.switch.toPerLocation
          : copy.switch.toCentral}
      </p>
      {blocked.length > 0 && (
        <p className="text-sm text-danger-600 dark:text-danger-400">
          {copy.switch.blockedWarning.replace(
            '{locations}',
            blocked.join(', ')
          )}
        </p>
      )}
      <label className="flex items-start gap-2 text-sm text-fg">
        <input
          type="checkbox"
          className="mt-0.5 h-4 w-4 accent-primary-600"
          checked={confirmed}
          onChange={event => setConfirmed(event.target.checked)}
        />
        {copy.switch.confirm}
      </label>
      <Button type="submit" size="sm" disabled={!confirmed || isSaving}>
        {isSaving ? copy.switch.saving : copy.switch.submit}
      </Button>
    </form>
  )
}
