import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { useFeatureFlag } from '@/features/feature-flags'
import { ForecastPanel } from '@/features/insights/components/forecast-panel'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.insights.forecast

/** Revenue to the financial year end, while Revenue forecasting is on (spec 010 slice S11, #9310 to #9312). */
export default function AdminForecastPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const forecasting = useFeatureFlag('RevenueForecasting')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="forecast">
      {forecasting ? <ForecastPanel /> : null}
    </AdminFrame>
  )
}
