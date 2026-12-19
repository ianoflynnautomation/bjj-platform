import type { JSX } from 'react'
import { Link } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { useFeatureFlag } from '@/features/feature-flags'

const copy = uiContent.gym.insightsNotice

interface InsightsNoticeProps {
  dataTestId?: string
}

/**
 * The organisation's privacy notice for member insights, shown where an adult joins while Member insights is on
 * (spec 010 FR-086a, #9324).
 */
export const InsightsNotice = function InsightsNotice({
  dataTestId,
}: InsightsNoticeProps): JSX.Element | null {
  const memberInsights = useFeatureFlag('MemberInsights')
  if (!memberInsights) {
    return null
  }
  return (
    <aside
      className="space-y-2 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      aria-labelledby="insights-notice-heading"
      data-testid={dataTestId}
    >
      <h2
        id="insights-notice-heading"
        className="text-sm font-semibold text-fg"
      >
        {copy.heading}
      </h2>
      <p className="text-sm text-fg-subtle">{copy.body}</p>
      <p className="text-sm text-fg-subtle">
        {copy.optOut}{' '}
        <Link
          to={paths.memberSettings.getHref()}
          className="rounded-sm font-semibold text-accent underline-offset-2 transition-colors hover:text-accent-hover hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
        >
          {copy.settingsLink}
        </Link>
      </p>
    </aside>
  )
}
