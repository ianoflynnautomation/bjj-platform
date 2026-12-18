import { useState, type JSX } from 'react'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { BillingTestIds } from '@/constants/billingDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { BillingSettingsPanel } from './billing-settings-panel'
import { DiscountsPanel } from './discounts-panel'

const copy = uiContent.billing.admin

/** Discounts for owners and managers (#9213); each location's rules for the owner (T108). */
export const BillingAdminPanel = function BillingAdminPanel(): JSX.Element {
  const staff = useStaff()
  const owner = mayUse(staff, 'billingSettings')
  const locations = useLocations()
  const [chosen, setChosen] = useState('')
  const open = (locations.data?.data ?? []).filter(
    location => location.state !== 'CLOSED'
  )
  const locationId = chosen !== '' ? chosen : (open[0]?.id ?? '')

  return (
    <section className="space-y-10" data-testid={BillingTestIds.ADMIN}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      <DiscountsPanel />
      {owner ? (
        <div className="space-y-4">
          {open.length > 1 && (
            <SelectField
              id="billing-settings-location"
              label={copy.settingsLocation}
              value={locationId}
              onChange={setChosen}
              options={open.map(location => ({
                value: location.id,
                label: location.name,
              }))}
              placeholder={copy.settingsLocation}
            />
          )}
          {locationId !== '' && (
            <BillingSettingsPanel locationId={locationId} />
          )}
        </div>
      ) : (
        <p className="text-sm text-fg-muted">{copy.ownerOnly}</p>
      )}
    </section>
  )
}
