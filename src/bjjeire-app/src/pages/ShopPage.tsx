import type { JSX } from 'react'
import { Navigate, useSearchParams } from 'react-router'
import PageErrorBoundary from '@/components/error/page-error-boundary'
import PageLayout from '@/components/layout/page-layout'
import { paths } from '@/config/paths'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { uiContent } from '@/config/ui-content'
import { FeaturedMerch } from '@/features/merch/components/featured-merch'
import { ShopPageHeader } from '@/features/merch/components/shop-page-header'

/** The old store directory's search and paging; nothing on Shop reads them now (#9009). */
const STALE_DIRECTORY_PARAMS = ['search', 'q', 'page', 'pageSize', 'county']

/**
 * Shop: this organisation's merch only, since the store directory was retired (spec 006,
 * #9007). With no product published it shows the heading and no placeholder
 * (#6003). An old link's directory search or page is dropped from the address,
 * replacing the entry (#9009); any other query, such as campaign tags, stays.
 */
export default function ShopPage(): JSX.Element {
  useDocumentTitle(uiContent.shop.documentTitle)
  const [searchParams] = useSearchParams()
  const stale = STALE_DIRECTORY_PARAMS.filter(name => searchParams.has(name))

  if (stale.length > 0) {
    const kept = new URLSearchParams(searchParams)
    for (const name of stale) {
      kept.delete(name)
    }
    return (
      <Navigate
        to={{ pathname: paths.shop.path, search: kept.toString() }}
        replace
      />
    )
  }

  return (
    <PageErrorBoundary errorMessage={uiContent.shop.errors.pageFailed}>
      <PageLayout>
        <ShopPageHeader />
        <FeaturedMerch />
      </PageLayout>
    </PageErrorBoundary>
  )
}
