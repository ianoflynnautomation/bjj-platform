import { useQuery } from '@tanstack/react-query'
import { memo, useMemo, type JSX, type ReactNode } from 'react'
import { createFeatureFlagClient } from '../client'
import type { FeatureFlagsMap } from '../definitions'
import { featureFlagQueryOptions } from '../query-options'
import { FeatureFlagContext } from './feature-flag-context'

interface FeatureFlagProviderProps {
  children: ReactNode
  /**
   * Resolved flag map. Boot computes this once before render. With `live`,
   * the provider asks again on focus and every 60 seconds (FR-008).
   *
   * Tests pass an explicit map and leave `live` off, so nothing refetches.
   */
  flags: FeatureFlagsMap
  /** Set only from bootstrap. Tests leave this off. */
  live?: boolean
}

export const FeatureFlagProvider = memo(function FeatureFlagProvider({
  children,
  flags,
  live = false,
}: FeatureFlagProviderProps): JSX.Element {
  const query = useQuery({
    ...featureFlagQueryOptions(),
    initialData: flags,
    enabled: live,
  })
  const resolved = query.data ?? flags
  const client = useMemo(() => createFeatureFlagClient(resolved), [resolved])
  return (
    <FeatureFlagContext.Provider value={client}>
      {children}
    </FeatureFlagContext.Provider>
  )
})
