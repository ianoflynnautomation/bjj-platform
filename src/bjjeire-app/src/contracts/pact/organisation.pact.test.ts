import { MatchersV3 } from '@pact-foundation/pact'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import {
  getLocations,
  getPaymentSettings,
  switchPaymentMode,
} from '@/features/organisation/api/organisation-api'
import type { SwitchPaymentModeCommand } from '@/types/organisation'
import { againstMock, createPact } from './pact-setup'

const { boolean, eachLike, integer, like, regex, string } = MatchersV3

const STAFF_AUTHORIZATION = regex('^Bearer .+$', 'Bearer staff-token')
const ID = regex('^[0-9a-f]{24}$', 'bbbbbbbbbbbbbbbbbbbbbbbb')
const PAYEE_STATE = regex(
  '^(NOT_CONNECTED|PENDING|CONNECTED)$',
  'NOT_CONNECTED'
)
const MODE = regex('^(CENTRAL|PER_LOCATION)$', 'CENTRAL')
const PAYMENTS = `${API_ROUTES.organisationAdmin}/payments`

const PAYMENT_SETTINGS = {
  mode: MODE,
  feeBasisPoints: integer(0),
  central: like({
    name: string('BJJ Éire'),
    state: PAYEE_STATE,
    sellingBlocked: boolean(false),
  }),
  locations: eachLike({
    locationId: ID,
    name: string('BJJ Éire'),
    state: PAYEE_STATE,
    locationState: regex('^(OPEN|CLOSED)$', 'OPEN'),
    sellingBlocked: boolean(false),
  }),
  version: integer(0),
}

describe('Pact - Organisation settings consumer contract', () => {
  // #9110: the locations page, and every form that chooses a location.
  it('GET /api/v1/organisation/admin/location returns a page of locations', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the organisation has a location')
      .uponReceiving('a request for the locations')
      .withRequest(
        'GET',
        `${API_ROUTES.organisationAdmin}/location`,
        builder => {
          builder.query({ page: '1', pageSize: '100' })
          builder.headers({ Authorization: STAFF_AUTHORIZATION })
        }
      )
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          data: eachLike({
            id: ID,
            name: string('BJJ Éire'),
            address: like({
              street: string('1 Quay Street'),
              postcode: string('D01'),
              city: string('Dublin'),
              country: regex('^[A-Z]{2}$', 'IE'),
            }),
            timeZone: string('Europe/Dublin'),
            currency: regex('^[A-Z]{3}$', 'EUR'),
            state: regex('^(OPEN|CLOSED)$', 'OPEN'),
            version: integer(0),
          }),
          pagination: like({
            currentPage: integer(1),
            hasNextPage: boolean(false),
          }),
        })
      })
      .executeTest(async mockServer => {
        const page = await againstMock(mockServer, () => getLocations(), {
          staff: true,
        })
        expect(page.data[0]?.timeZone).toBe('Europe/Dublin')
      })
  })

  // #9120: the fee and each account's state, shown before anything is sold.
  it('GET /api/v1/organisation/admin/payments returns the payment settings', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the organisation has a location')
      .uponReceiving('a request for the payment settings')
      .withRequest('GET', PAYMENTS, builder => {
        builder.headers({ Authorization: STAFF_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(PAYMENT_SETTINGS)
      })
      .executeTest(async mockServer => {
        const settings = await againstMock(
          mockServer,
          () => getPaymentSettings(),
          { staff: true }
        )
        expect(settings.feeBasisPoints).toBe(0)
      })
  })

  // #9125: the switch carries the owner's confirmation and the version last read.
  it('PUT /api/v1/organisation/admin/payments/mode switches the mode', async () => {
    const pact = createPact()
    const command = {
      mode: 'PER_LOCATION',
      confirm: true,
      version: 0,
    } satisfies SwitchPaymentModeCommand

    await pact
      .addInteraction()
      .given('the organisation has a location')
      .uponReceiving('a confirmed switch to an account per location')
      .withRequest('PUT', `${PAYMENTS}/mode`, builder => {
        builder.headers({
          Authorization: STAFF_AUTHORIZATION,
          'Content-Type': 'application/json',
        })
        builder.jsonBody(command)
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({ ...PAYMENT_SETTINGS, mode: 'PER_LOCATION' })
      })
      .executeTest(async mockServer => {
        const settings = await againstMock(
          mockServer,
          () => switchPaymentMode(command),
          { staff: true }
        )
        expect(settings.mode).toBe('PER_LOCATION')
      })
  })
})
