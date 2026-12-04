import { MatchersV3 } from '@pact-foundation/pact'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { createPact } from './pact-setup'

const { eachLike, string } = MatchersV3

describe('Pact - Academy suggestions consumer contract', () => {
  // #9013: names only, from confirmed sign-ups.
  it('GET /api/v1/bjjeire-competition/academies returns academy names', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('confirmed sign-ups name academies')
      .uponReceiving('a request for academy suggestions')
      .withRequest('GET', API_ROUTES.academySuggestions, builder => {
        builder.query({ q: 'gy' })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(eachLike({ name: string('Gym X') }))
      })
      .executeTest(async mockServer => {
        const response = await fetch(
          `${mockServer.url}${API_ROUTES.academySuggestions}?q=gy`
        )
        expect(response.ok).toBe(true)
        const body = (await response.json()) as { name: string }[]
        expect(body[0].name).toBe('Gym X')
      })
  })
})
