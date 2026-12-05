import type { JSX } from 'react'
import { NavLink } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { cn } from '@/lib/cn'

const { tabs } = uiContent.admin

const tabClass =
  'rounded-md px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-500'
const activeClass =
  'bg-primary-50 text-primary-700 dark:bg-primary-950/50 dark:text-primary-300'
const inactiveClass = 'text-fg-muted hover:bg-surface-solid hover:text-fg'

/**
 * The admin area's parts (#8005): the overview always, Competitions while BJJ
 * Éire competitions are on, Shop and Dashboard while merch is on, Accounts
 * while either is on. A tab stays marked on the detail pages under it.
 */
export const AdminTabs = function AdminTabs(): JSX.Element {
  const competitions = useFeatureFlag('Competitions')
  const shop = useFeatureFlag('Merch')
  const items = [
    {
      to: paths.admin.getHref(),
      label: tabs.overview,
      testId: AdminTestIds.TAB_OVERVIEW,
      end: true,
      shown: true,
    },
    {
      to: paths.adminCompetitions.getHref(),
      label: tabs.competitions,
      testId: AdminTestIds.TAB_COMPETITIONS,
      end: false,
      shown: competitions,
    },
    {
      to: paths.adminShop.getHref(),
      label: tabs.shop,
      testId: AdminTestIds.TAB_SHOP,
      end: false,
      shown: shop,
    },
    {
      // One account serves both parts, so its tools stay while either is on (#7030, ADR-0019).
      to: paths.adminAccounts.getHref(),
      label: tabs.accounts,
      testId: AdminTestIds.TAB_ACCOUNTS,
      end: false,
      shown: competitions || shop,
    },
    {
      // Locations serve both parts, so the tab stays while either is on (#9110).
      to: paths.adminLocations.getHref(),
      label: tabs.locations,
      testId: AdminTestIds.TAB_LOCATIONS,
      end: false,
      shown: competitions || shop,
    },
    {
      to: paths.adminDashboard.getHref(),
      label: tabs.dashboard,
      testId: AdminTestIds.TAB_DASHBOARD,
      end: false,
      shown: shop,
    },
  ].filter(item => item.shown)

  return (
    <nav
      aria-label={tabs.label}
      className="flex flex-wrap gap-1"
      data-testid={AdminTestIds.TABS}
    >
      {items.map(item => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.end}
          className={({ isActive }) =>
            cn(tabClass, isActive ? activeClass : inactiveClass)
          }
          data-testid={item.testId}
        >
          {item.label}
        </NavLink>
      ))}
    </nav>
  )
}
