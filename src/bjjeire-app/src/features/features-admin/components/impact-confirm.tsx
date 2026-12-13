import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'

interface ImpactConfirmProps {
  impact: readonly string[]
  disabled: boolean
  onConfirm: () => void
  onCancel: () => void
}

const copy = uiContent.featuresAdmin.impact

/** What stops until the owner confirms switching a feature off (#9204). */
export const ImpactConfirm = function ImpactConfirm({
  impact,
  disabled,
  onConfirm,
  onCancel,
}: ImpactConfirmProps): JSX.Element {
  return (
    <section
      aria-labelledby="features-impact-heading"
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={FeaturesTestIds.IMPACT}
    >
      <h2
        id="features-impact-heading"
        className="text-lg font-semibold text-fg"
      >
        {copy.heading}
      </h2>
      <ul className="space-y-1 text-sm text-fg">
        {impact.map(line => (
          <li key={line}>{line}</li>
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
