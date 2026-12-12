import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import { redeemOnce } from '../utils/redeem-once'

/**
 * Signs in with an emailed link (#9101, #9106). True once it signed in, false
 * when it is not valid. A link works once, so it is never retried or refetched.
 */
export function useRedeemedLink(token: string): UseQueryResult<boolean> {
  return useQuery({
    queryKey: ['staff-link', token],
    queryFn: () => redeemOnce(token),
    retry: false,
    staleTime: Infinity,
    gcTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  })
}
