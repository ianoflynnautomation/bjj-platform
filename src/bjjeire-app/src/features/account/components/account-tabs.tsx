import type { JSX } from 'react'
import { NavLink } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AccountTabsTestIds } from '@/constants/accountDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { cn } from '@/lib/cn'

const { tabs } = uiContent.account

const tabClass =
  'rounded-md px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring-focus'
const activeClass = 'bg-accent-subtle text-accent'
const inactiveClass = 'text-fg-muted hover:bg-surface-solid hover:text-fg'

/**
 * The account's sections (#7002): details always, sign-ups while competitions
 * are on, orders while merch is on, and bookings while Booking is on (spec 010 #9240).
 */
export const AccountTabs = function AccountTabs(): JSX.Element {
  const signUps = useFeatureFlag('Competitions')
  const orders = useFeatureFlag('Merch')
  const bookings = useFeatureFlag('Booking')
  const phone = useFeatureFlag('MemberApp')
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
    {
      to: paths.memberBookings.getHref(),
      label: tabs.bookings,
      testId: AccountTabsTestIds.BOOKINGS,
      shown: bookings,
      exact: true,
    },
    {
      to: paths.memberHome.getHref(),
      label: tabs.phone,
      testId: AccountTabsTestIds.PHONE,
      shown: phone,
      exact: true,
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
