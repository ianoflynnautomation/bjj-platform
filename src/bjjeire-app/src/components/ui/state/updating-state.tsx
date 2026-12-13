import type { JSX } from 'react'
import { BackgroundFetchingIndicatorTestIds } from '@/constants/commonDataTestIds'
import { uiContent } from '@/config/ui-content'

interface BackgroundFetchingIndicatorProps {
  'data-testid'?: string
}

const BackgroundFetchingIndicator = function BackgroundFetchingIndicator({
  'data-testid': dataTestId = BackgroundFetchingIndicatorTestIds.ROOT,
}: BackgroundFetchingIndicatorProps): JSX.Element {
  return (
    <div
      className="absolute -top-4 left-1/2 z-10 -translate-x-1/2 transform rounded-full bg-surface-solid px-3 py-1 text-xs font-semibold text-accent shadow-card ring-1 ring-hairline"
      role="status"
      aria-live="polite"
      data-testid={dataTestId}
    >
      {uiContent.shared.updating}
    </div>
  )
}

export default BackgroundFetchingIndicator
