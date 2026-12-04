import { afterAll, afterEach, beforeAll, vi } from 'vitest'
import { resetBranding } from '@/config/branding'
import { server } from './msw/server'
import { resetCompetitionIdCounter } from './factories/competition.factory'
import { resetResultIdCounter } from './factories/result.factory'
import { resetRegistrationIdCounter } from './factories/registration.factory'
import { resetProductIdCounter } from './factories/product.factory'
import { resetOrderIdCounter } from './factories/order.factory'
import './setup-tests'

vi.mock('@/config/env', () => ({
  env: {
    API_URL: 'http://localhost',
    APP_URL: 'http://localhost:5173',
    PAGE_NUMBER: 1,
    PAGE_SIZE: 20,
    ORGANISATION_NAME: 'BJJ Éire',
    LOGO_URL: '',
    FAVICON_URL: '',
    CONTACT_EMAIL: 'info@bjj-eire.com',
  },
}))

vi.mock('@/lib/msal-config', () => ({
  msalInstance: {
    initialize: (): Promise<void> => Promise.resolve(),
    getAllAccounts: (): object[] => [],
    acquireTokenSilent: vi.fn(),
  },
  loginRequest: { scopes: [] },
}))

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterAll(() => server.close())

afterEach(() => {
  resetBranding()
  server.resetHandlers()
  resetCompetitionIdCounter()
  resetProductIdCounter()
  resetOrderIdCounter()
  resetResultIdCounter()
  resetRegistrationIdCounter()
})
