import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'

interface PresetActionsProps {
  disabled: boolean
  onEssentials: () => void
  onComplete: () => void
}

const copy = uiContent.featuresAdmin.presets

/** Essentials and Complete. Each shows its change list before anything is written. */
export const PresetActions = function PresetActions({
  disabled,
  onEssentials,
  onComplete,
}: PresetActionsProps): JSX.Element {
  return (
    <div className="space-y-3">
      <h2 className="text-lg font-semibold text-fg">{copy.label}</h2>
      <div className="flex flex-wrap gap-3">
        <Button
          type="button"
          onClick={onEssentials}
          disabled={disabled}
          data-testid={FeaturesTestIds.PRESET_ESSENTIALS}
        >
          {copy.essentials}
        </Button>
        <Button
          type="button"
          variant="outline"
          onClick={onComplete}
          disabled={disabled}
          data-testid={FeaturesTestIds.PRESET_COMPLETE}
        >
          {copy.complete}
        </Button>
      </div>
      <p className="text-sm text-fg-subtle">{copy.essentialsHint}</p>
      <p className="text-sm text-fg-subtle">{copy.completeHint}</p>
    </div>
  )
}
