import type { JSX } from 'react'
import PageErrorBoundary from '@/components/error/page-error-boundary'
import PageLayout from '@/components/layout/page-layout'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { uiContent } from '@/config/ui-content'
import { useFeatureFlag } from '@/features/feature-flags'
import { StoreDirectory } from '@/features/stores/components/store-directory'
import { StoresPageHeader } from '@/features/stores/components/stores-page-header'
import { FeaturedMerch } from '@/features/merch/components/featured-merch'

/**
 * Shop: the merch section above the store directory. The route is open while
 * Stores or Merch is on. With Stores off the page shows the merch section only,
 * with no directory, search or store request (#6028). With Merch off
 * FeaturedMerch renders nothing and requests nothing (#6026).
 */
export default function ShopPage(): JSX.Element {
  useDocumentTitle(uiContent.shop.documentTitle)
  const directoryOn = useFeatureFlag('Stores')

  if (directoryOn) {
    return <StoreDirectory featured={<FeaturedMerch />} />
  }

  return (
    <PageErrorBoundary errorMessage={uiContent.shop.errors.pageFailed}>
      <PageLayout>
        <StoresPageHeader />
        <FeaturedMerch />
      </PageLayout>
    </PageErrorBoundary>
  )
}
