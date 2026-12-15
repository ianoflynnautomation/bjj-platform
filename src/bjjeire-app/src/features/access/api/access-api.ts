import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { AccessLogPage } from '@/types/kiosk'

/** The access log, newest first. Owners and managers only. */
export const getAccessLog = (): Promise<AccessLogPage> =>
  api.get(`${API_RESOURCE_ROUTES.accessAdmin}/log`, {
    params: { page: 1, pageSize: 20 },
  })
