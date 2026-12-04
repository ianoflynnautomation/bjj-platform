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
  id: 'competitions' | 'shop' | 'about'
}

// The Irish directory was retired (spec 006, #9001): no Gyms or Events entry.
const FEATURE_NAV_ITEMS = [
  {
    flag: 'BjjEireCompetitions',
    id: 'competitions',
    route: paths.competitions,
  },
  { flag: 'Merch', id: 'shop', route: paths.shop },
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
