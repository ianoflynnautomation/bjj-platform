// The competitor tenant (Entra External ID, ADR-0012): a separate MSAL
// instance from the organiser's, with its own client id and authority.
// `VITE_APP_ACCOUNT_*` values are baked in at build time (ADR-0006).
import {
  PublicClientApplication,
  type Configuration,
} from '@azure/msal-browser'
import { env } from '@/config/env'

const accountMsalConfig: Configuration = {
  auth: {
    clientId: env.ACCOUNT_CLIENT_ID,
    ...(env.ACCOUNT_AUTHORITY ? { authority: env.ACCOUNT_AUTHORITY } : {}),
    redirectUri: globalThis.location.origin,
  },
  cache: { cacheLocation: 'memoryStorage' },
}

export const accountMsalInstance = new PublicClientApplication(
  accountMsalConfig
)

export const accountLoginRequest = {
  scopes: [env.ACCOUNT_SCOPE],
}
