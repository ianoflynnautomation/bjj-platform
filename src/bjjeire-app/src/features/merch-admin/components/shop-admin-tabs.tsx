import { useRef, type JSX, type KeyboardEvent, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { uiContent } from '@/config/ui-content'
import { MerchAdminOrderTestIds } from '@/constants/merchDataTestIds'
import { cn } from '@/lib/cn'

const { tabs: copy } = uiContent.merchAdmin

// The sales dashboard is the admin area's own tab (#8005), not one of these.
const SHOP_ADMIN_TABS = ['products', 'orders', 'settings'] as const
type ShopAdminTab = (typeof SHOP_ADMIN_TABS)[number]

interface ShopAdminTabsProps {
  panels: Record<ShopAdminTab, ReactNode>
}

/**
 * The shop admin's sections as tabs. The open tab is in the address (`?tab=orders`), so a reload or a shared link
 * opens the same one. Arrow keys move between tabs, as the WAI-ARIA tabs pattern describes.
 */
export const ShopAdminTabs = function ShopAdminTabs({
  panels,
}: ShopAdminTabsProps): JSX.Element {
  const [searchParams, setSearchParams] = useSearchParams()
  const asked = searchParams.get('tab')
  const current: ShopAdminTab = SHOP_ADMIN_TABS.includes(asked as ShopAdminTab)
    ? (asked as ShopAdminTab)
    : 'products'
  const buttons = useRef<
    Partial<Record<ShopAdminTab, HTMLButtonElement | null>>
  >({})

  function open(tab: ShopAdminTab): void {
    setSearchParams(tab === 'products' ? {} : { tab }, { replace: true })
  }

  function handleKey(event: KeyboardEvent<HTMLButtonElement>): void {
    const index = SHOP_ADMIN_TABS.indexOf(current)
    let next: number | null = null
    if (event.key === 'ArrowRight') {
      next = (index + 1) % SHOP_ADMIN_TABS.length
    } else if (event.key === 'ArrowLeft') {
      next = (index - 1 + SHOP_ADMIN_TABS.length) % SHOP_ADMIN_TABS.length
    } else if (event.key === 'Home') {
      next = 0
    } else if (event.key === 'End') {
      next = SHOP_ADMIN_TABS.length - 1
    }
    if (next !== null) {
      event.preventDefault()
      const tab = SHOP_ADMIN_TABS[next]
      open(tab)
      buttons.current[tab]?.focus()
    }
  }

  return (
    <div className="space-y-8">
      <div
        role="tablist"
        aria-label={copy.ariaLabel}
        className="flex flex-wrap gap-x-1 border-b border-hairline"
        data-testid={MerchAdminOrderTestIds.TABS}
      >
        {SHOP_ADMIN_TABS.map(tab => {
          const selected = tab === current
          return (
            <button
              key={tab}
              ref={element => {
                buttons.current[tab] = element
              }}
              type="button"
              role="tab"
              id={`shop-admin-tab-${tab}`}
              aria-selected={selected}
              aria-controls={`shop-admin-panel-${tab}`}
              tabIndex={selected ? 0 : -1}
              onClick={() => open(tab)}
              onKeyDown={handleKey}
              className={cn(
                '-mb-px border-b-2 px-3 py-2 text-sm whitespace-nowrap sm:px-4 font-semibold focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus',
                selected
                  ? 'border-primary-600 text-fg'
                  : 'border-transparent text-fg-subtle hover:text-fg'
              )}
            >
              {copy[tab]}
            </button>
          )
        })}
      </div>
      <div
        role="tabpanel"
        id={`shop-admin-panel-${current}`}
        aria-labelledby={`shop-admin-tab-${current}`}
      >
        {panels[current]}
      </div>
    </div>
  )
}
