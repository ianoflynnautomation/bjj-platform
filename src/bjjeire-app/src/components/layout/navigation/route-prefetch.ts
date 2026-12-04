import { noop, useQueryClient, type QueryClient } from '@tanstack/react-query'
import {
  getUpcomingBjjEireCompetitions,
  UPCOMING_BJJEIRE_COMPETITIONS_KEY,
} from '@/features/bjjeire-competitions/hooks/useUpcomingBjjEireCompetitions'
import {
  useFeatureFlagClient,
  type FeatureFlagClient,
} from '@/features/feature-flags'

const PREFETCH_STALE_TIME = 30_000

// Each entry primes the exact cache entry its page reads on mount. Keep the
// query key in sync with the feature hook.
const registry: Partial<
  Record<
    string,
    (queryClient: QueryClient, flags: FeatureFlagClient) => Promise<void>
  >
> = {
  competitions: (queryClient, flags) =>
    flags.isEnabled('BjjEireCompetitions')
      ? queryClient
          .query({
            queryKey: UPCOMING_BJJEIRE_COMPETITIONS_KEY,
            queryFn: getUpcomingBjjEireCompetitions,
            staleTime: PREFETCH_STALE_TIME,
          })
          // Discard the data and swallow errors, as prefetchQuery did.
          .then(noop, noop)
      : Promise.resolve(),
}

/** Warm a route's data. No-op for routes without a query (e.g. About). */
export function prefetchRouteData(
  queryClient: QueryClient,
  id: string,
  flags: FeatureFlagClient
): void {
  void registry[id]?.(queryClient, flags)
}

/** Returns a handler that prefetches a nav route's data on hover/focus. */
export function useRoutePrefetch(): (id: string) => void {
  const queryClient = useQueryClient()
  const flags = useFeatureFlagClient()
  return (id: string) => prefetchRouteData(queryClient, id, flags)
}
