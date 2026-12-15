import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { QueuedCheckIn } from '@/lib/kiosk-device'
import type {
  CheckInCommand,
  CheckInResultDto,
  KioskPairResultDto,
  KioskTodayDto,
} from '@/types/kiosk'

const kiosk = `${API_RESOURCE_ROUTES.attendance}/kiosk`

export const getKioskToday = (): Promise<KioskTodayDto> =>
  api.get(`${kiosk}/today`)

export const checkIn = (command: CheckInCommand): Promise<CheckInResultDto> =>
  api.post(`${kiosk}/check-in`, command)

export const syncCheckIns = (
  checkIns: QueuedCheckIn[]
): Promise<{ results: CheckInResultDto[] }> =>
  api.post(`${kiosk}/sync`, { checkIns })

export const pairKiosk = (
  locationId: string,
  name: string
): Promise<KioskPairResultDto> =>
  api.post(`${kiosk}/pair`, { locationId, name })
