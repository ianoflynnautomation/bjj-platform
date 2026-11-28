import { useMemo } from 'react'
import { paths } from '@/config/paths'
import {
  isRequirementEnabled,
  useFeatureFlagClient,
  type FeatureFlagRequirement,
} from '@/features/feature-flags'

interface NavItem {
  to: string
  label: string
  id: 'events' | 'gyms' | 'competitions' | 'shop' | 'about'
}

const FEATURE_NAV_ITEMS = [
  { flag: 'BjjEvents', id: 'events', route: paths.events },
  { flag: 'Gyms', id: 'gyms', route: paths.gyms },
  { flag: 'Competitions', id: 'competitions', route: paths.competitions },
  // Shop stays while either the directory or merch is on (#6028).
  { flag: ['Stores', 'Merch'], id: 'shop', route: paths.shop },
] as const satisfies readonly {
  flag: FeatureFlagRequirement
  id: NavItem['id']
  route: { readonly label: string; getHref: () => string }
}[]

export function useNavItems(): NavItem[] {
  const client = useFeatureFlagClient()

  return useMemo(() => {
    const items: NavItem[] = FEATURE_NAV_ITEMS.filter(item =>
      isRequirementEnabled(client, item.flag)
    ).map(item => ({
      to: item.route.getHref(),
      label: item.route.label,
      id: item.id,
    }))
    items.push({
      to: paths.about.getHref(),
      label: paths.about.label,
      id: 'about',
    })
    return items
  }, [client])
}
