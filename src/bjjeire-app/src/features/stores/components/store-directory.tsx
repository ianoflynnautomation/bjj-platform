import type { JSX, ReactNode } from 'react'
import { ListSearchInput } from '@/components/ui/search/list-search-input'
import { ListPageShell } from '@/components/layout/list-page-shell'
import { uiContent } from '@/config/ui-content'
import { StoresPageTestIds } from '@/constants/storeDataTestIds'
import { useStoresPage } from '../hooks/useStoresPage'
import { StoresList } from './store-list'
import { StoresPageHeader } from './stores-page-header'

const { search, errors, noData } = uiContent.shop

interface StoreDirectoryProps {
  /** Shown above the directory search; search and paging never touch it. */
  featured?: ReactNode
}

/** The store directory on Shop, with its search and paging (#4006). Mounted only while Stores is on. */
export const StoreDirectory = function StoreDirectory({
  featured,
}: StoreDirectoryProps): JSX.Element {
  const page = useStoresPage()
  const {
    filteredItems: filteredStores,
    paginationInfo,
    isLoading,
    search: storeSearch,
  } = page

  return (
    <ListPageShell
      content={{ errorMessage: errors.loadFailed, search, noData }}
      page={page}
      renderList={data => <StoresList stores={data} />}
      header={
        <StoresPageHeader
          totalStores={
            storeSearch.isSearchActive
              ? filteredStores.length
              : paginationInfo?.totalItems
          }
        />
      }
      featured={featured}
      filterBar={
        <div className="w-full sm:max-w-160">
          <ListSearchInput
            inputId="store-search"
            content={search}
            value={storeSearch.searchTerm}
            onChange={storeSearch.setSearchTerm}
            onClear={storeSearch.clearSearch}
            disabled={isLoading}
            dataTestId={StoresPageTestIds.SEARCH}
          />
        </div>
      }
    />
  )
}
