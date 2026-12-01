import type { ComponentType, JSX, SVGProps } from 'react'
import { NavLink } from 'react-router'
import { cn } from '@/lib/cn'
import { GitHubIcon } from '@/components/ui/icons/github-icon'
import { env } from '@/config/env'
import { NavigationTestIds } from '@/constants/commonDataTestIds'
import { uiContent } from '@/config/ui-content'
import { useNavItems } from './use-nav-items'
import { useRoutePrefetch } from './route-prefetch'
import { paths } from '@/config/paths'
import { BasketTestIds } from '@/constants/merchDataTestIds'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { useFeatureFlagClient } from '@/features/feature-flags'
import { useBasket } from '@/features/merch/hooks/useBasket'
import { basketUnits } from '@/features/merch/utils/basket'

const activeClass =
  'border-primary-600 bg-primary-50 text-primary-800 dark:border-primary-400 dark:bg-primary-900/40 dark:text-primary-300'
const inactiveClass =
  'border-transparent text-fg-subtle hover:border-primary-500/40 hover:bg-muted hover:text-fg'

interface MobileMenuProps {
  onLinkClick: () => void
  /** The organiser is signed in and the admin area exists (#8002). */
  showAdmin: boolean
  /** The bar's theme toggle, repeated here for phones too narrow to show it in the bar. */
  themeSwitch: {
    label: string
    Icon: ComponentType<SVGProps<SVGSVGElement>>
    onSwitch: () => void
  }
}

export const MobileMenu = function MobileMenu({
  onLinkClick,
  showAdmin,
  themeSwitch,
}: MobileMenuProps): JSX.Element {
  const navItems = useNavItems()
  const prefetch = useRoutePrefetch()
  // #6026: no basket while merch is switched off. On a phone the bar has no room for the basket icon.
  const showBasket = useFeatureFlagClient().isEnabled('Merch')
  const units = basketUnits(useBasket())
  return (
    <div
      id="mobile-menu-panel"
      className="absolute z-30 w-full border-b border-hairline bg-surface-solid lg:hidden"
      data-testid={NavigationTestIds.MOBILE_PANEL}
    >
      <div className="space-y-1 px-2 pb-3 pt-2">
        {navItems.map(({ id, to, label }) => (
          <NavLink
            key={id}
            to={to}
            onClick={onLinkClick}
            onMouseEnter={() => prefetch(id)}
            onFocus={() => prefetch(id)}
            className={({ isActive }) =>
              cn(
                'block rounded-md border-l-4 px-3 py-2 text-base font-medium transition-colors',
                isActive ? activeClass : inactiveClass
              )
            }
            data-testid={NavigationTestIds.MOBILE_LINK}
          >
            {label}
          </NavLink>
        ))}
        {showBasket && (
          <NavLink
            to={paths.basket.getHref()}
            onClick={onLinkClick}
            className={({ isActive }) =>
              cn(
                'block rounded-md border-l-4 px-3 py-2 text-base font-medium transition-colors',
                isActive ? activeClass : inactiveClass
              )
            }
            data-testid={BasketTestIds.MENU_LINK}
          >
            {uiContent.merch.basketBadge.menuLabel(units)}
          </NavLink>
        )}
        {showAdmin && (
          <NavLink
            to={paths.admin.getHref()}
            onClick={onLinkClick}
            className={({ isActive }) =>
              cn(
                'block rounded-md border-l-4 px-3 py-2 text-base font-medium transition-colors',
                isActive ? activeClass : inactiveClass
              )
            }
            data-testid={AdminTestIds.MENU_LINK}
          >
            {uiContent.admin.headerLink}
          </NavLink>
        )}
        <button
          type="button"
          onClick={themeSwitch.onSwitch}
          className={cn(
            'flex w-full items-center gap-3 rounded-md border-l-4 px-3 py-2 text-left text-base font-medium min-[360px]:hidden',
            inactiveClass
          )}
          data-testid={NavigationTestIds.MOBILE_THEME_TOGGLE}
        >
          <themeSwitch.Icon className="h-5 w-5" aria-hidden="true" />
          {themeSwitch.label}
        </button>
        {env.GITHUB_URL && (
          <a
            href={env.GITHUB_URL}
            target="_blank"
            rel="noopener noreferrer"
            className={cn(
              'flex items-center gap-3 rounded-md border-l-4 px-3 py-2 text-base font-medium',
              inactiveClass
            )}
            aria-label={uiContent.navigation.githubLinkLabel}
            data-testid={NavigationTestIds.GITHUB_LINK}
          >
            <GitHubIcon className="h-5 w-5" />
            {uiContent.navigation.githubLinkLabel}
          </a>
        )}
      </div>
    </div>
  )
}
