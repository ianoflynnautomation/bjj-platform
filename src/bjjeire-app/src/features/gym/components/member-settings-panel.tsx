import { isAxiosError } from 'axios'
import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import {
  useInsightsOptOut,
  useSaveInsightsOptOut,
} from '../hooks/useInsightsOptOut'

const copy = uiContent.gym.settings

interface MemberSettingsPanelProps {
  dataTestId?: string
}

/** The signed-in member's member insights choice (FR-086a, #9324). It never shows a label. */
export const MemberSettingsPanel = function MemberSettingsPanel({
  dataTestId,
}: MemberSettingsPanelProps): JSX.Element {
  const choice = useInsightsOptOut()
  const save = useSaveInsightsOptOut()

  if (choice.isPending) {
    return <LoadingState />
  }
  if (choice.isError) {
    if (isAxiosError(choice.error) && choice.error.response?.status === 404) {
      return <p className="text-sm text-fg">{copy.notMember}</p>
    }
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void choice.refetch()}
      />
    )
  }
  const optedOut = choice.data.optOut
  return (
    <section
      className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      aria-labelledby="member-settings-insights"
      data-testid={dataTestId}
    >
      <h2
        id="member-settings-insights"
        className="text-lg font-semibold text-fg"
      >
        {copy.insightsHeading}
      </h2>
      <p className="text-sm text-fg-subtle">{copy.insightsBody}</p>
      <label className="flex items-center gap-3 text-sm font-medium text-fg">
        <input
          type="checkbox"
          className="h-4 w-4 rounded accent-accent focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
          checked={optedOut}
          disabled={save.isPending}
          onChange={event => save.mutate({ optOut: event.target.checked })}
        />
        {copy.optOut}
      </label>
      <p role="status" className="text-sm text-fg-muted">
        {optedOut ? copy.optedOut : copy.optedIn}
      </p>
      {save.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.saveFailed}
        </p>
      )}
    </section>
  )
}
