import type { JSX } from 'react'
import { NavLink } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { cn } from '@/lib/cn'

const copy = uiContent.memberApp.nav

const linkClass =
  'rounded-md px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring-focus'
const activeClass = 'bg-accent-subtle text-accent'
const inactiveClass = 'text-fg-muted hover:bg-surface-solid hover:text-fg'

/** The phone's sections. A feature that is off is not listed (#9273). */
export const MemberAppNav = function MemberAppNav(): JSX.Element {
  const gym = useFeatureFlag('Gym')
  const booking = useFeatureFlag('Booking')
  const belts = useFeatureFlag('BeltTracking')
  const billing = useFeatureFlag('Billing')
  const items = [
    { to: paths.memberHome.getHref(), label: copy.home, shown: true },
    {
      to: paths.memberTimetable.getHref(),
      label: copy.timetable,
      shown: gym,
    },
    {
      to: paths.memberBookings.getHref(),
      label: copy.bookings,
      shown: booking,
    },
    {
      to: paths.memberMembership.getHref(),
      label: copy.membership,
      shown: gym,
    },
    {
      to: paths.memberProgress.getHref(),
      label: copy.progress,
      shown: belts,
    },
    {
      to: paths.memberBilling.getHref(),
      label: copy.billing,
      shown: billing,
    },
    {
      to: paths.memberSettings.getHref(),
      label: copy.settings,
      shown: true,
    },
  ].filter(item => item.shown)

  return (
    <nav
      aria-label={copy.label}
      className="flex flex-wrap gap-1 border-b border-hairline pb-2"
      data-testid={GymTestIds.MEMBER_APP_NAV}
    >
      {items.map(item => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.to === paths.memberHome.path}
          className={({ isActive }) =>
            cn(linkClass, isActive ? activeClass : inactiveClass)
          }
        >
          {item.label}
        </NavLink>
      ))}
    </nav>
  )
}
