import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { featureName } from '@/config/content/features'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'
import type { FeatureScope, PresetResult } from '@/types/features'

interface ChangeListProps {
  result: PresetResult
  disabled: boolean
  onConfirm: () => void
  onCancel: () => void
}

const copy = uiContent.featuresAdmin.changeList

function scopeText(scope: FeatureScope): string {
  if (scope === 'allLocations') {
    return uiContent.featuresAdmin.onEverywhere
  }
  if (scope === 'chosenLocations') {
    return uiContent.featuresAdmin.onChosen
  }
  return uiContent.featuresAdmin.off
}

/** The preset's changes, shown before the owner confirms them (#9201). */
export const ChangeList = function ChangeList({
  result,
  disabled,
  onConfirm,
  onCancel,
}: ChangeListProps): JSX.Element {
  const impacts = result.impacts.flatMap(item => item.impact)
  return (
    <section
      aria-labelledby="features-change-list-heading"
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={FeaturesTestIds.CHANGE_LIST}
    >
      <h2
        id="features-change-list-heading"
        className="text-lg font-semibold text-fg"
      >
        {copy.heading}
      </h2>
      {result.changes.length === 0 ? (
        <p className="text-sm text-fg-subtle">{copy.empty}</p>
      ) : (
        <ul className="space-y-1 text-sm text-fg">
          {result.changes.map(change => (
            <li key={change.feature}>
              {featureName(change.feature)}: {scopeText(change.scope)}
            </li>
          ))}
        </ul>
      )}
      {impacts.length > 0 && (
        <ul className="space-y-1 text-sm text-fg-subtle">
          {impacts.map(line => (
            <li key={line}>{line}</li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap gap-3">
        <Button
          type="button"
          onClick={onConfirm}
          disabled={disabled}
          data-testid={FeaturesTestIds.CONFIRM}
        >
          {copy.confirm}
        </Button>
        <Button
          type="button"
          variant="outline"
          onClick={onCancel}
          disabled={disabled}
          data-testid={FeaturesTestIds.CANCEL}
        >
          {copy.cancel}
        </Button>
      </div>
    </section>
  )
}
