import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  DashboardDrilldownDto,
  DashboardFigureRef,
  GymDashboardDto,
} from '@/types/insights'

const dashboard = API_RESOURCE_ROUTES.dashboardAdmin

/** Today's figures at every location the staff member reaches (#9280, #9282). */
export const getDashboard = (): Promise<GymDashboardDto> => api.get(dashboard)

/** The records one figure counts; their count, or for revenue their sum, is the figure (#9281). */
export const getDashboardFigure = (
  figure: DashboardFigureRef
): Promise<DashboardDrilldownDto> =>
  api.get(`${dashboard}/figure/${encodeURIComponent(figure.key)}`, {
    params: figure.currency ? { currency: figure.currency } : undefined,
  })
