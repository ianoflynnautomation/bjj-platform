import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { useLocations } from '@/features/organisation/hooks/useLocations'

interface LocationChooserProps {
  locationIds: readonly string[]
  disabled: boolean
  onSave: (locationIds: string[]) => void
}

const copy = uiContent.featuresAdmin

/** Gym features can be on at chosen open locations. Insights stay organisation-wide. */
export const LocationChooser = function LocationChooser({
  locationIds,
  disabled,
  onSave,
}: LocationChooserProps): JSX.Element {
  const locations = useLocations()
  const [selected, setSelected] = useState<string[]>([...locationIds])
  const [empty, setEmpty] = useState(false)
  const open = (locations.data?.data ?? []).filter(
    location => location.state === 'OPEN'
  )

  function toggle(id: string): void {
    setEmpty(false)
    setSelected(current =>
      current.includes(id)
        ? current.filter(item => item !== id)
        : [...current, id]
    )
  }

  function save(): void {
    if (selected.length === 0) {
      setEmpty(true)
      return
    }
    onSave(selected)
  }

  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-semibold text-fg-muted">
        {copy.chooseLocations}
      </legend>
      {locations.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.locationsFailed}
        </p>
      )}
      {open.map(location => (
        <label
          key={location.id}
          className="flex items-center gap-2 text-sm text-fg"
        >
          <input
            type="checkbox"
            checked={selected.includes(location.id)}
            onChange={() => toggle(location.id)}
            disabled={disabled}
          />
          {location.name}
        </label>
      ))}
      {empty && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.locationsHint}
        </p>
      )}
      <Button
        type="button"
        variant="outline"
        size="sm"
        onClick={save}
        disabled={disabled}
      >
        {copy.saveLocations}
      </Button>
    </fieldset>
  )
}
