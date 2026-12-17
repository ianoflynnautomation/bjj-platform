import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useLocations } from '@/features/organisation/hooks/useLocations'
import type { BeltRankDto, BeltSystemDto } from '@/types/belts'
import { useSaveBeltSystem } from '../hooks/useBelts'
import { RequirementSection } from './requirement-section'

const copy = uiContent.gym.belts

interface BeltSystemEditorProps {
  system: BeltSystemDto
}

/**
 * One belt system: its name, each rank's name, colour and stripes, and the
 * locations that use it (#9230). Saving sends the whole system with the
 * version read; a change applies to future promotions.
 */
export const BeltSystemEditor = function BeltSystemEditor({
  system,
}: BeltSystemEditorProps): JSX.Element {
  const save = useSaveBeltSystem(system.id)
  const locations = useLocations()
  const [name, setName] = useState(system.name)
  const [ranks, setRanks] = useState<BeltRankDto[]>(system.ranks)
  const [locationIds, setLocationIds] = useState<string[]>(system.locationIds)
  const openLocations = (locations.data?.data ?? []).filter(
    location => location.state === 'OPEN' || locationIds.includes(location.id)
  )

  function updateRank(key: string, change: Partial<BeltRankDto>): void {
    setRanks(current =>
      current.map(rank => (rank.key === key ? { ...rank, ...change } : rank))
    )
  }

  function toggleLocation(id: string, used: boolean): void {
    setLocationIds(current =>
      used ? [...current, id] : current.filter(other => other !== id)
    )
  }

  function submit(): void {
    save.mutate({
      name: name.trim(),
      ranks,
      locationIds,
      version: system.version,
    })
  }

  return (
    <section
      className="space-y-6 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={GymTestIds.BELT_SYSTEM}
      aria-label={system.name}
    >
      <form
        className="space-y-4"
        onSubmit={event => {
          event.preventDefault()
          submit()
        }}
      >
        <FormField
          id={`belt-system-${system.id}-name`}
          label={copy.systemName}
          value={name}
          onChange={setName}
        />
        <div className="space-y-3">
          {ranks.map(rank => (
            <fieldset
              key={rank.key}
              className="grid gap-3 sm:grid-cols-3"
              aria-label={rank.name}
            >
              <FormField
                id={`belt-${system.id}-${rank.key}-name`}
                label={copy.rankName(rank.name)}
                value={rank.name}
                onChange={value => updateRank(rank.key, { name: value })}
              />
              <div>
                <label
                  htmlFor={`belt-${system.id}-${rank.key}-colour`}
                  className="text-sm font-semibold text-fg-muted"
                >
                  {copy.rankColour(rank.name)}
                </label>
                <input
                  id={`belt-${system.id}-${rank.key}-colour`}
                  type="color"
                  value={rank.colour}
                  onChange={event =>
                    updateRank(rank.key, { colour: event.target.value })
                  }
                  className="mt-1 block h-10 w-full cursor-pointer rounded-lg border bg-surface-solid p-1 shadow-card focus:outline-none focus:ring-2 focus:ring-ring-focus"
                />
              </div>
              <FormField
                id={`belt-${system.id}-${rank.key}-stripes`}
                label={copy.rankStripes(rank.name)}
                type="number"
                inputMode="numeric"
                value={String(rank.stripes)}
                onChange={value =>
                  updateRank(rank.key, {
                    stripes: Math.min(Math.max(Number(value) || 0, 0), 4),
                  })
                }
              />
            </fieldset>
          ))}
        </div>
        <fieldset className="space-y-2">
          <legend className="text-sm font-semibold text-fg-muted">
            {copy.locationsLabel}
          </legend>
          {openLocations.map(location => (
            <label
              key={location.id}
              className="flex items-center gap-2 text-sm text-fg"
            >
              <input
                type="checkbox"
                checked={locationIds.includes(location.id)}
                onChange={event =>
                  toggleLocation(location.id, event.target.checked)
                }
              />
              {location.name}
            </label>
          ))}
        </fieldset>
        {save.isSuccess && (
          <p role="status" className="text-sm text-fg">
            {copy.saved}
          </p>
        )}
        {save.isError && (
          <p
            role="alert"
            className="text-sm text-danger-600 dark:text-danger-400"
          >
            {copy.saveFailed}
          </p>
        )}
        <Button
          type="submit"
          disabled={save.isPending || name.trim() === ''}
          data-testid={GymTestIds.BELT_SYSTEM_SAVE}
        >
          {save.isPending ? copy.saving : copy.save}
        </Button>
      </form>
      <RequirementSection system={system} />
    </section>
  )
}
