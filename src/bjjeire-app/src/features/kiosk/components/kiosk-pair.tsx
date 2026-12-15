import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { AdminSignInGate } from '@/features/admin/components/admin-sign-in-gate'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { NotAllowed } from '@/features/staff/components/not-allowed'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { saveDeviceToken } from '@/lib/kiosk-device'
import { pairKiosk } from '../api/kiosk-api'

const copy = uiContent.kiosk

interface KioskPairProps {
  onPaired: (token: string) => void
}

export const KioskPair = function KioskPair({
  onPaired,
}: KioskPairProps): JSX.Element {
  return (
    <AdminSignInGate message={copy.signInMessage}>
      <PairForm onPaired={onPaired} />
    </AdminSignInGate>
  )
}

const PairForm = function PairForm({ onPaired }: KioskPairProps): JSX.Element {
  const staff = useStaff()
  const locations = useLocations()
  const [locationId, setLocationId] = useState('')
  const [name, setName] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const options = (locations.data?.data ?? [])
    .filter(location => location.state === 'OPEN')
    .map(location => ({ value: location.id, label: location.name }))

  if (!mayUse(staff, 'kioskPair')) {
    return <NotAllowed />
  }

  async function submit(): Promise<void> {
    if (locationId === '' || name.trim() === '' || busy) {
      setError(copy.pairFailed)
      return
    }
    setBusy(true)
    setError(null)
    try {
      const paired = await pairKiosk(locationId, name.trim())
      await saveDeviceToken(paired.deviceToken)
      onPaired(paired.deviceToken)
    } catch {
      setError(copy.pairFailed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form
      className="mx-auto max-w-lg space-y-4 px-4 py-8"
      data-testid={KioskTestIds.PAIR}
      onSubmit={event => {
        event.preventDefault()
        void submit()
      }}
    >
      <div className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.pairHeading}</h1>
        <p className="text-sm text-fg-subtle">{copy.pairIntro}</p>
      </div>
      {error !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <SelectField
        id="kiosk-location"
        label={copy.pairLocation}
        value={locationId}
        onChange={setLocationId}
        options={options}
        placeholder={copy.pairLocationPlaceholder}
      />
      <FormField
        id="kiosk-name"
        label={copy.pairName}
        value={name}
        onChange={setName}
      />
      <Button
        type="submit"
        disabled={busy}
        data-testid={KioskTestIds.PAIR_SUBMIT}
      >
        {busy ? copy.pairing : copy.pairSubmit}
      </Button>
    </form>
  )
}
