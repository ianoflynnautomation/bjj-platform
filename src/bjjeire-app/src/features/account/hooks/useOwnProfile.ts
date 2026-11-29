import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { AccountDto } from '@/types/account'
import { getOwnProfile } from '../api/account-api'
import { OWN_PROFILE_KEY } from '../api/query-keys'

/** The caller's profile. Before their first save it has `saved: false` and only the email. */
export function useOwnProfile(): UseQueryResult<AccountDto> {
  return useQuery({ queryKey: OWN_PROFILE_KEY, queryFn: getOwnProfile })
}
