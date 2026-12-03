import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { getGyms } from '@/features/gyms/api/get-gyms'
import type {
  AccountDto,
  CompetitorHistoryDto,
  SaveAccountCommand,
} from '@/types/account'
import type { GymDto } from '@/types/gyms'

const ME = `${API_RESOURCE_ROUTES.account}/me`

/** The API's largest page, and a ceiling well above the directory's size. */
const GYM_PAGE_SIZE = 100
const MAX_GYM_PAGES = 10

export const getOwnProfile = (): Promise<AccountDto> => api.get(ME)

export const saveOwnProfile = (
  command: SaveAccountCommand
): Promise<AccountDto> => api.put(ME, command)

export const getOwnHistory = (): Promise<CompetitorHistoryDto> =>
  api.get(`${ME}/competitions`)

export const deleteOwnAccount = (): Promise<void> => api.delete(ME)

/** The API's file name for the data export, from its Content-Disposition (#7028). */
export const ACCOUNT_DATA_FILE_NAME = 'bjjeire-account-data.json'

/**
 * Everything BJJ Éire holds about the holder, as the JSON text the API sends
 * (#7028). Kept as text so the saved file is exactly what the API wrote.
 */
export const exportOwnData = (): Promise<string> =>
  api.get(`${ME}/export`, { responseType: 'text' })

/**
 * Every gym in the directory, for the academy picker to search. The directory
 * has no name search, and is small enough to filter in the browser.
 */
export async function getAllDirectoryGyms(): Promise<GymDto[]> {
  const gyms: GymDto[] = []
  for (let page = 1; page <= MAX_GYM_PAGES; page += 1) {
    const response = await getGyms({ page, pageSize: GYM_PAGE_SIZE })
    gyms.push(...response.data)
    if (!response.pagination.hasNextPage) {
      break
    }
  }
  return gyms
}
