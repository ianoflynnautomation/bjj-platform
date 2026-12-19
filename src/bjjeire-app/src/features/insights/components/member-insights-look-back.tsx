import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { useMemberInsightsLookBack } from '../hooks/useMemberInsights'
import { fill } from '../utils/dashboard-format'
import { longDate } from '../utils/forecast-format'

const copy = uiContent.insights.memberInsights.lookBack

interface MemberInsightsLookBackProps {
  locationId: string
  dataTestId?: string
}

/** Of the members labelled drifting 90 to 180 days ago, how many cancelled (#9323). Hidden when it cannot be read. */
export const MemberInsightsLookBack = function MemberInsightsLookBack({
  locationId,
  dataTestId,
}: MemberInsightsLookBackProps): JSX.Element | null {
  const lookBack = useMemberInsightsLookBack(locationId)
  const data = lookBack.data
  if (data === undefined) {
    return null
  }
  const values = {
    labelled: String(data.labelledDrifting),
    cancelled: String(data.cancelled),
    from: longDate(data.from),
    to: longDate(data.to),
  }
  return (
    <section
      className="space-y-2 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={dataTestId}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      <p className="text-sm text-fg">
        {data.labelledDrifting === 0
          ? fill(copy.none, values)
          : fill(copy.summary, values)}
      </p>
    </section>
  )
}
