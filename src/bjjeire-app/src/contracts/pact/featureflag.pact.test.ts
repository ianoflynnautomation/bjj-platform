import { MatchersV3 } from '@pact-foundation/pact'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { getFeatureFlags } from '@/features/feature-flags/api/get-feature-flags'
import { getFeatureLocations } from '@/features/feature-flags/api/get-feature-locations'
import {
  FEATURE_FLAG_NAMES,
  type FeatureFlagName,
} from '@/features/feature-flags/definitions'
import { againstMock, createPact } from './pact-setup'

const { boolean } = MatchersV3

/** The location every fresh database already has. */
const BOOTSTRAP_LOCATION = 'bbbbbbbbbbbbbbbbbbbbbbbb'

const ORGANISATION_FLAGS: readonly FeatureFlagName[] =
  FEATURE_FLAG_NAMES.filter(name => name !== 'Competitions' && name !== 'Merch')

function flagBody(
  names: readonly FeatureFlagName[]
): Record<string, ReturnType<typeof boolean>> {
  return Object.fromEntries(names.map(name => [name, boolean()]))
}

describe('Pact - FeatureFlag consumer contract', () => {
  it('GET /api/v1/featureflag returns a map of boolean flags', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('feature flags are configured')
      .uponReceiving('a request for feature flags')
      .withRequest('GET', API_ROUTES.featureFlags)
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(flagBody(FEATURE_FLAG_NAMES))
      })
      .executeTest(async mockServer => {
        const body = (await againstMock(mockServer, () =>
          getFeatureFlags()
        )) as Record<string, unknown>
        for (const name of FEATURE_FLAG_NAMES) {
          expect(
            typeof body[name],
            `Feature flag '${name}' should be a boolean`
          ).toBe('boolean')
        }
      })
  })

  it('GET /api/v1/featureflag/locations returns organisation flags per open location', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('feature flags are configured')
      .uponReceiving('a request for feature flags by location')
      .withRequest('GET', API_ROUTES.featureFlagsLocations)
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          [BOOTSTRAP_LOCATION]: flagBody(ORGANISATION_FLAGS),
        })
      })
      .executeTest(async mockServer => {
        const body = await againstMock(mockServer, () => getFeatureLocations())
        const here = body[BOOTSTRAP_LOCATION]
        for (const name of ORGANISATION_FLAGS) {
          expect(
            typeof here?.[name],
            `Location flag '${name}' should be a boolean`
          ).toBe('boolean')
        }
      })
  })
})
