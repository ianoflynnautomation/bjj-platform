import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type {
  AccountDto,
  CompetitorHistoryDto,
  SaveAccountCommand,
} from '@/types/account'

const ME = `${API_RESOURCE_ROUTES.account}/me`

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
