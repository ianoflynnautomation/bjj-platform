import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import type { BeltSystemDto, SaveRankRequirementCommand } from '@/types/belts'
import { useRequirements, useSaveRequirement } from '../hooks/useBelts'
import { stepLabel } from '../utils/belt-format'

const copy = uiContent.gym.belts.requirements

interface RequirementSectionProps {
  system: BeltSystemDto
}

/** Every step after the first rank: each stripe, then the next belt. */
function stepsOf(system: BeltSystemDto): { value: string; label: string }[] {
  const ranks = [...system.ranks].sort((a, b) => a.order - b.order)
  return ranks.flatMap((rank, index) => {
    const stripes = Array.from({ length: rank.stripes + 1 }, (_, n) => n)
    return stripes
      .filter(n => index > 0 || n > 0)
      .map(n => ({
        value: `${rank.key}:${n}`,
        label: stepLabel({ rankName: rank.name, stripes: n }),
      }))
  })
}

function optionalNumber(value: string): number | undefined {
  const trimmed = value.trim()
  return trimmed === '' ? undefined : Number(trimmed)
}

/** The requirements on a system's steps, and a form to set one (#9230). */
export const RequirementSection = function RequirementSection({
  system,
}: RequirementSectionProps): JSX.Element {
  const requirements = useRequirements(system.id)
  const save = useSaveRequirement()
  const [step, setStep] = useState('')
  const [minClasses, setMinClasses] = useState('')
  const [minWeeks, setMinWeeks] = useState('')
  const [minAge, setMinAge] = useState('')
  const rows = requirements.data ?? []
  const rankNames = new Map(system.ranks.map(rank => [rank.key, rank.name]))
  const formId = `requirement-${system.id}`

  function submit(): void {
    const [toRank, toStripes] = step.split(':')
    if (toRank === undefined || toStripes === undefined) {
      return
    }
    const command: SaveRankRequirementCommand = {
      beltSystemId: system.id,
      toRank,
      toStripes: Number(toStripes),
    }
    const classes = optionalNumber(minClasses)
    const weeks = optionalNumber(minWeeks)
    const age = optionalNumber(minAge)
    if (classes !== undefined) {
      command.minClasses = classes
    }
    if (weeks !== undefined) {
      command.minWeeksAtRank = weeks
    }
    if (age !== undefined) {
      command.minAge = age
    }
    save.mutate(command)
  }

  return (
    <div className="space-y-4">
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {requirements.isPending && <LoadingState message={copy.heading} />}
      {requirements.isError && (
        <ErrorState
          message={uiContent.gym.belts.loadFailed}
          onRetry={() => void requirements.refetch()}
        />
      )}
      {requirements.isSuccess && rows.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {requirements.isSuccess && rows.length > 0 && (
        <ul aria-label={copy.heading} className="space-y-1">
          {rows.map(requirement => (
            <li key={requirement.id} className="text-sm text-fg">
              <span className="font-medium">
                {stepLabel({
                  rankName:
                    rankNames.get(requirement.toRank) ?? requirement.toRank,
                  stripes: requirement.toStripes,
                })}
              </span>
              {(
                [
                  [copy.minClasses, requirement.minClasses],
                  [copy.minWeeksAtRank, requirement.minWeeksAtRank],
                  [copy.minAge, requirement.minAge],
                ] as const
              )
                .filter(([, value]) => typeof value === 'number')
                .map(([label, value]) => (
                  <span key={label} className="text-fg-muted">
                    {` · ${label}: ${String(value)}`}
                  </span>
                ))}
            </li>
          ))}
        </ul>
      )}
      <form
        className="grid gap-3 sm:grid-cols-2"
        data-testid={GymTestIds.REQUIREMENT_FORM}
        onSubmit={event => {
          event.preventDefault()
          submit()
        }}
      >
        <SelectField
          id={`${formId}-step`}
          label={copy.step}
          value={step}
          onChange={setStep}
          options={stepsOf(system)}
          placeholder={copy.step}
        />
        <FormField
          id={`${formId}-classes`}
          label={copy.minClasses}
          type="number"
          inputMode="numeric"
          value={minClasses}
          onChange={setMinClasses}
        />
        <FormField
          id={`${formId}-weeks`}
          label={copy.minWeeksAtRank}
          type="number"
          inputMode="numeric"
          value={minWeeks}
          onChange={setMinWeeks}
        />
        <FormField
          id={`${formId}-age`}
          label={copy.minAge}
          type="number"
          inputMode="numeric"
          value={minAge}
          onChange={setMinAge}
        />
        {save.isSuccess && (
          <p role="status" className="text-sm text-fg sm:col-span-2">
            {copy.saved}
          </p>
        )}
        {save.isError && (
          <p
            role="alert"
            className="text-sm text-danger-600 sm:col-span-2 dark:text-danger-400"
          >
            {copy.saveFailed}
          </p>
        )}
        <div className="sm:col-span-2">
          <Button type="submit" disabled={save.isPending || step === ''}>
            {copy.save}
          </Button>
        </div>
      </form>
    </div>
  )
}
