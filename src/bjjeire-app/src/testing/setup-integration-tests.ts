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

/**
 * The staff session lives in module memory; each test starts signed out. Imported here, not at the
 * top, so a test file's vi.mock of what staff-auth imports (such as @/lib/webauthn) still applies.
 * A test file that mocks staff-auth itself has no session to forget: the mock refuses the reset.
 */
async function resetStaffSession(): Promise<void> {
  try {
    const { resetAdminSessionForTests } = await import('@/lib/staff-auth')
    resetAdminSessionForTests()
    const { resetRedemptionsForTests } =
      await import('@/features/staff/utils/redeem-once')
    resetRedemptionsForTests()
  } catch {
    // staff-auth is mocked in this file.
  }
}

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterAll(() => server.close())

afterEach(async () => {
  resetBranding()
  await resetStaffSession()
  server.resetHandlers()
  resetCompetitionIdCounter()
  resetProductIdCounter()
  resetOrderIdCounter()
  resetResultIdCounter()
  resetRegistrationIdCounter()
})
