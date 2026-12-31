import { PactV4, SpecificationVersion } from '@pact-foundation/pact'
import path from 'node:path'
import { env } from '@/config/env'

/** SPA consumer. A later service that calls another service uses its own consumer name. */
export const CONSUMER_NAME = 'BjjEireWeb'
/** This API. A split service uses the name of that service as the provider. */
export const PROVIDER_NAME = 'BjjEireApi'

/**
 * Bearer value the provider stub turns into a signed-in account holder.
 * The account-auth stand-in in `pact-test-setup.ts` reads {@link pactAuth}.
 */
export const PACT_ACCOUNT_TOKEN = 'competitor-token'

/**
 * Bearer value the provider verification swaps for the owner's real staff token. A staff
 * token is signed with the organisation's own key and expires in 15 minutes (ADR-0024), so
 * the pact cannot carry a working one.
 */
export const PACT_STAFF_TOKEN = 'staff-token'

/**
 * Tokens the mocked sessions return. A null account token means a guest: no Authorization
 * header. A null staff token leaves the SPA's own staff session in charge.
 */
export const pactAuth: { token: string | null; staffToken: string | null } = {
  token: null,
  staffToken: null,
}

export function createPact(): PactV4 {
  return new PactV4({
    consumer: CONSUMER_NAME,
    provider: PROVIDER_NAME,
    dir: path.resolve(process.cwd(), 'pacts'),
    spec: SpecificationVersion.SPECIFICATION_VERSION_V4,
    logLevel: 'warn',
  })
}

/**
 * Runs one interaction through the SPA's API client, aimed at the Pact mock.
 * The pact is then the request that client sends, not a hand-written fetch.
 */
export async function againstMock<T>(
  mockServer: { url: string },
  run: () => Promise<T>,
  options?: { signedIn?: boolean; staff?: boolean }
): Promise<T> {
  const previousUrl = env.API_URL
  const previousToken = pactAuth.token
  const previousStaffToken = pactAuth.staffToken
  env.API_URL = mockServer.url
  pactAuth.token = options?.signedIn === true ? PACT_ACCOUNT_TOKEN : null
  pactAuth.staffToken = options?.staff === true ? PACT_STAFF_TOKEN : null
  try {
    return await run()
  } finally {
    env.API_URL = previousUrl
    pactAuth.token = previousToken
    pactAuth.staffToken = previousStaffToken
  }
}
