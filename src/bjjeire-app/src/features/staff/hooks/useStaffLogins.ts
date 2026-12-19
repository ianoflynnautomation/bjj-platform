import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { PaginatedResponse } from '@/types/common'
import type { StaffLoginDto, SupportGrantDto } from '@/types/staff'
import { getStaffLogins, getSupportGrants } from '../api/staff-api'
import { STAFF_LOGINS_KEY, SUPPORT_GRANTS_KEY } from '../api/query-keys'

/**
 * Invited and active staff logins, for the owner's staff page and a report's recipients. Pass `enabled: false` for a
 * role that cannot list staff.
 */
export function useStaffLogins(
  enabled = true
): UseQueryResult<PaginatedResponse<StaffLoginDto>> {
  return useQuery({
    queryKey: STAFF_LOGINS_KEY,
    queryFn: getStaffLogins,
    retry: false,
    enabled,
  })
}

/** Support access the owners gave, newest first. Not asked for under support access itself. */
export function useSupportGrants(
  enabled: boolean
): UseQueryResult<PaginatedResponse<SupportGrantDto>> {
  return useQuery({
    queryKey: SUPPORT_GRANTS_KEY,
    queryFn: getSupportGrants,
    enabled,
    retry: false,
  })
}
