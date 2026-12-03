import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type { AdminAccountDto } from '@/types/account'

const { accountAdmin } = API_RESOURCE_ROUTES

/** The account whose verified email is exactly `email`; 404 when none has it (#7030). */
export const getAccountByEmail = (email: string): Promise<AdminAccountDto> =>
  api.get(accountAdmin, { params: { email } })

/** Deletes an account on its holder's request, as self-service would (#7031). */
export const deleteAccount = (id: string): Promise<void> =>
  api.delete(`${accountAdmin}/${encodeURIComponent(id)}`)
