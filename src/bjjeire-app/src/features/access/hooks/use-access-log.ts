import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { AccessLogPage } from '@/types/kiosk'
import { getAccessLog } from '../api/access-api'

export function useAccessLog(): UseQueryResult<AccessLogPage> {
  return useQuery({
    queryKey: ['admin-access-log'],
    queryFn: getAccessLog,
    retry: false,
  })
}
