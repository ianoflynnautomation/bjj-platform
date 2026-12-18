import { skipToken, useQuery, type UseQueryResult } from '@tanstack/react-query'
import type {
  DashboardDrilldownDto,
  DashboardFigureRef,
  GymDashboardDto,
} from '@/types/insights'
import { getDashboard, getDashboardFigure } from '../api/get-dashboard'
import { INSIGHTS_DASHBOARD_KEY, INSIGHTS_FIGURE_KEY } from '../api/query-keys'

/** Today's figures. Read again each minute and on focus, so check-ins show as they happen. */
export function useDashboard(): UseQueryResult<GymDashboardDto> {
  return useQuery({
    queryKey: INSIGHTS_DASHBOARD_KEY,
    queryFn: getDashboard,
    refetchInterval: 60_000,
    retry: false,
  })
}

/** The records behind one figure; nothing is read until a figure is chosen. */
export function useDashboardFigure(
  figure: DashboardFigureRef | null
): UseQueryResult<DashboardDrilldownDto> {
  return useQuery({
    queryKey: [...INSIGHTS_FIGURE_KEY, figure?.key, figure?.currency],
    queryFn:
      figure === null
        ? skipToken
        : (): Promise<DashboardDrilldownDto> => getDashboardFigure(figure),
    retry: false,
  })
}
