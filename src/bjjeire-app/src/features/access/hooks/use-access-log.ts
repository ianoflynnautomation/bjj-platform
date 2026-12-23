import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import type { AccessLogPage } from '@/types/kiosk'
import { getAccessLog } from '../api/access-api'
import { ACCESS_LOG_KEY } from '../api/query-keys'

export function useAccessLog(): UseQueryResult<AccessLogPage> {
  return useQuery({
    queryKey: ACCESS_LOG_KEY,
    queryFn: getAccessLog,
    retry: false,
  })
}
