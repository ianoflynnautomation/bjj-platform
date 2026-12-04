import type { JSX } from 'react'
import { ListPageHeader } from '@/components/ui/page-header/list-page-header'
import { ShopPageTestIds } from '@/constants/merchDataTestIds'
import { uiContent } from '@/config/ui-content'

/** The Shop page's heading (#9007). */
export const ShopPageHeader = function ShopPageHeader(): JSX.Element {
  return (
    <ListPageHeader
      title={uiContent.shop.pageTitle.all}
      titleAs="h1"
      showTotal={false}
      testIds={{
        root: ShopPageTestIds.HEADER,
        title: ShopPageTestIds.HEADER_TITLE,
        total: ShopPageTestIds.HEADER_TOTAL,
      }}
    />
  )
}
