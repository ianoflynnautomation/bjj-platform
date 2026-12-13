import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { featureDescription, featureName } from '@/config/content/features'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'
import type { FeatureScope, FeatureSettingView } from '@/types/features'
import { isFeatureOn, isInsightsFeature } from '../utils/feature-target'
import { LocationChooser } from './location-chooser'

interface FeatureRowProps {
  row: FeatureSettingView
  busy: boolean
  onSwitch: (
    row: FeatureSettingView,
    scope: FeatureScope,
    locationIds: string[]
  ) => void
}

const copy = uiContent.featuresAdmin

function scopeText(scope: FeatureScope): string {
  if (scope === 'allLocations') {
    return copy.onEverywhere
  }
  if (scope === 'chosenLocations') {
    return copy.onChosen
  }
  return copy.off
}

function named(template: string, name: string): string {
  return template.replace('{name}', name)
}

/** One feature on the owner's page: what it does, the plan, whether it is on, and what it needs. */
export const FeatureRow = function FeatureRow({
  row,
  busy,
  onSwitch,
}: FeatureRowProps): JSX.Element {
  const [choosing, setChoosing] = useState(false)
  const name = featureName(row.descriptionKey)
  const on = isFeatureOn(row.scope)
  const follows = row.feature === 'Timetable'
  const gymFeature =
    !isInsightsFeature(row.feature) && row.feature !== 'Timetable'
  const needs =
    row.needs.length === 0
      ? copy.needsNone
      : row.needs.map(feature => featureName(feature)).join(', ')

  return (
    <li
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={FeaturesTestIds.ROW}
      data-feature={row.feature}
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1">
          <h3 className="text-base font-semibold text-fg">{name}</h3>
          <p className="text-sm text-fg-subtle">
            {featureDescription(row.descriptionKey)}
          </p>
        </div>
        {follows ? (
          <p className="text-sm text-fg-muted">{copy.followsMembers}</p>
        ) : (
          <Button
            type="button"
            variant={on ? 'outline' : 'solid'}
            size="sm"
            role="switch"
            aria-checked={on}
            disabled={busy || (!row.entitled && !on)}
            onClick={() => onSwitch(row, on ? 'off' : 'allLocations', [])}
          >
            {named(on ? copy.switchOff : copy.switchOn, name)}
          </Button>
        )}
      </div>
      <p className="text-sm text-fg-muted">
        {row.entitled ? copy.included : copy.notIncluded}
      </p>
      <p className="text-sm text-fg">{scopeText(row.scope)}</p>
      <p className="text-sm text-fg-subtle">
        {copy.needsLabel}: {needs}
      </p>
      {row.readOnlyUntil ? (
        <p className="text-sm text-fg-muted">{copy.readOnly}</p>
      ) : null}
      {gymFeature && (row.entitled || on) && (
        <div className="space-y-3">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setChoosing(current => !current)}
            disabled={busy}
          >
            {copy.chooseLocations}
          </Button>
          {choosing && (
            <LocationChooser
              key={row.version}
              locationIds={row.locationIds}
              disabled={busy}
              onSave={locationIds =>
                onSwitch(row, 'chosenLocations', locationIds)
              }
            />
          )}
        </div>
      )}
    </li>
  )
}
