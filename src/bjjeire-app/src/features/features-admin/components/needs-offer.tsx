import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { featureName } from '@/config/content/features'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'

interface NeedsOfferProps {
  missing: readonly string[]
  disabled: boolean
  onConfirm: () => void
  onCancel: () => void
}

const copy = uiContent.featuresAdmin.needsOffer

/** Offers to switch on the features this one needs (#9203). */
export const NeedsOffer = function NeedsOffer({
  missing,
  disabled,
  onConfirm,
  onCancel,
}: NeedsOfferProps): JSX.Element {
  return (
    <section
      aria-labelledby="features-needs-heading"
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={FeaturesTestIds.NEEDS_OFFER}
    >
      <h2 id="features-needs-heading" className="text-lg font-semibold text-fg">
        {copy.heading}
      </h2>
      <ul className="space-y-1 text-sm text-fg">
        {missing.map(feature => (
          <li key={feature}>{featureName(feature)}</li>
        ))}
      </ul>
      <div className="flex flex-wrap gap-3">
        <Button type="button" onClick={onConfirm} disabled={disabled}>
          {copy.confirm}
        </Button>
        <Button
          type="button"
          variant="outline"
          onClick={onCancel}
          disabled={disabled}
        >
          {copy.cancel}
        </Button>
      </div>
    </section>
  )
}
