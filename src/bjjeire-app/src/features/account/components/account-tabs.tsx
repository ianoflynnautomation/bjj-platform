import type { JSX } from 'react'
import { NavLink } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AccountTabsTestIds } from '@/constants/accountDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { cn } from '@/lib/cn'

const { tabs } = uiContent.account

const tabClass =
  'rounded-md px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-500'
const activeClass =
  'bg-primary-50 text-primary-700 dark:bg-primary-950/50 dark:text-primary-300'
const inactiveClass = 'text-fg-muted hover:bg-surface-solid hover:text-fg'

/**
 * The account's sections (#7002): details always, sign-ups while BJJ Éire
 * competitions are on, orders while merch is on.
 */
export const AccountTabs = function AccountTabs(): JSX.Element {
  const signUps = useFeatureFlag('BjjEireCompetitions')
  const orders = useFeatureFlag('Merch')
  const items = [
    {
      to: paths.accountProfile.getHref(),
      label: tabs.details,
      testId: AccountTabsTestIds.DETAILS,
      shown: true,
      // Exact: nothing sits under Details.
      exact: true,
    },
    {
      to: paths.accountSignUps.getHref(),
      label: tabs.signUps,
      testId: AccountTabsTestIds.SIGN_UPS,
      shown: signUps,
      exact: true,
    },
    {
      to: paths.accountOrders.getHref(),
      label: tabs.orders,
      testId: AccountTabsTestIds.ORDERS,
      shown: orders,
      // An order's own page sits under Orders, so the tab stays current there.
      exact: false,
    },
  ].filter(item => item.shown)

  return (
    <nav
      aria-label={tabs.label}
      className="flex flex-wrap gap-1 border-b border-hairline pb-2"
      data-testid={AccountTabsTestIds.ROOT}
    >
      {items.map(item => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.exact}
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
