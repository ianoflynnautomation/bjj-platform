import { useState, type JSX } from 'react'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { PosTestIds } from '@/constants/posDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import type { SaleDto } from '@/types/pos'
import { useCatalogue, usePosLocations } from '../hooks/usePos'
import { CloseTill } from './close-till'
import { SaleBuilder } from './sale-builder'
import { SaleView } from './sale-view'
import { TillSetup } from './till-setup'

const copy = uiContent.pos

/** The front desk's till at one location: a sale at a time, then closing the day (spec 010 slice S9). */
export const TillPanel = function TillPanel(): JSX.Element {
  const staff = useStaff()
  const posLocations = usePosLocations()
  const reach = staff?.locationIds ?? []
  const locationIds = posLocations.ids.filter(
    id => reach.length === 0 || reach.includes(id)
  )
  const names = useLocations(mayUse(staff, 'locations'))
  const nameOf = (id: string): string =>
    names.data?.data.find(location => location.id === id)?.name ?? id
  const [chosenLocation, setChosenLocation] = useState('')
  const locationId = locationIds.includes(chosenLocation)
    ? chosenLocation
    : (locationIds[0] ?? '')
  const catalogue = useCatalogue(locationId)
  const [sale, setSale] = useState<SaleDto | null>(null)
  const current = sale?.locationId === locationId ? sale : null

  return (
    <section className="space-y-8" data-testid={PosTestIds.TILL}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {locationIds.length > 1 && (
        <SelectField
          id="pos-location"
          label={copy.location}
          value={locationId}
          onChange={setChosenLocation}
          options={locationIds.map(id => ({ value: id, label: nameOf(id) }))}
          placeholder={copy.locationPlaceholder}
        />
      )}
      {catalogue.isPending && locationId !== '' && (
        <LoadingState message={copy.loading} />
      )}
      {catalogue.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void catalogue.refetch()}
        />
      )}
      {catalogue.data !== undefined && (
        <div className="grid gap-6 lg:grid-cols-[2fr_1fr]">
          <div className="space-y-6">
            {current === null ? (
              <SaleBuilder
                key={locationId}
                locationId={locationId}
                catalogue={catalogue.data}
                onStarted={setSale}
              />
            ) : (
              <SaleView
                key={current.id}
                started={current}
                readers={catalogue.data.readers}
                onDone={() => setSale(null)}
              />
            )}
            {mayUse(staff, 'tillSetup') && (
              <TillSetup locationId={locationId} catalogue={catalogue.data} />
            )}
          </div>
          <CloseTill
            key={locationId}
            locationId={locationId}
            canClose={mayUse(staff, 'tillClose')}
          />
        </div>
      )}
    </section>
  )
}
