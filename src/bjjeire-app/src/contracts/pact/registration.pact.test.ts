import { MatchersV3 } from '@pact-foundation/pact'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import {
  cancelRegistration,
  changeRegistrationDivision,
  createRegistration,
  getCompetitionCompetitors,
  getEligibleDivisions,
  getOwnRegistrations,
  resumeCheckout,
} from '@/features/registrations/api/registration-api'
import type {
  ChangeDivisionCommand,
  CreateRegistrationCommand,
} from '@/types/registrations'
import { againstMock, createPact } from './pact-setup'

const { boolean, eachLike, integer, string, regex } = MatchersV3

// Ids fixed by the provider states in PactProviderVerificationIT.
const COMPETITION_ID = '0123456789abcdef0123aaaa'
const DIVISION_ID = '0123456789abcdef0123cccc'
const REGISTRATION_ID = '0123456789abcdef0123bbbb'
const OTHER_DIVISION_ID = '0123456789abcdef0123eeee'

const ACCOUNT_AUTHORIZATION = regex('^Bearer .+$', 'Bearer competitor-token')
const INSTANT = regex(
  String.raw`^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$`,
  '2026-05-31T00:30:00Z'
)
const ID = regex('^[0-9a-f]{24}$', REGISTRATION_ID)
const STATUS = regex(
  'AWAITING_PAYMENT|CONFIRMED|CANCELLED|EXPIRED',
  'AWAITING_PAYMENT'
)

const DIVISION_BODY = {
  id: string(DIVISION_ID),
  discipline: regex('GI|NO_GI', 'GI'),
  gender: regex('MALE|FEMALE', 'FEMALE'),
  ageCategory: regex('ADULT|MASTER_[1-5]', 'ADULT'),
  belt: regex('WHITE|BLUE|PURPLE|BROWN|BLACK', 'BLUE'),
  weightClass: string('-64 kg'),
}

const CHECKOUT_BODY = {
  registrationId: ID,
  checkoutUrl: regex('^https://.+$', 'https://checkout.stripe.com/c/pay/cs_1'),
  holdExpiresAt: INSTANT,
}

describe('Pact - BJJ Éire competition sign-up consumer contract', () => {
  it('GET /api/v1/competition/{id}/eligible-division returns the divisions the competitor may enter', async () => {
    const pact = createPact()
    const path = `${API_ROUTES.competitions}/${COMPETITION_ID}/eligible-division`

    await pact
      .addInteraction()
      .given('a competitor with a profile and a competition open for sign-up')
      .uponReceiving('a request for the divisions the competitor may enter')
      .withRequest('GET', path, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(eachLike(DIVISION_BODY))
      })
      .executeTest(async mockServer => {
        const divisions = await againstMock(
          mockServer,
          () => getEligibleDivisions(COMPETITION_ID),
          { signedIn: true }
        )
        expect(divisions.length).toBeGreaterThan(0)
      })
  })

  it('POST /api/v1/registration starts a sign-up and returns the Checkout page', async () => {
    const pact = createPact()
    const command = {
      competitionId: COMPETITION_ID,
      divisionId: DIVISION_ID,
      acceptPublicListing: true,
      acceptTerms: true,
    } satisfies CreateRegistrationCommand

    await pact
      .addInteraction()
      .given('a competitor with a profile and a competition open for sign-up')
      .uponReceiving('a sign-up for one division')
      .withRequest('POST', API_ROUTES.registration, builder => {
        builder.headers({
          Authorization: ACCOUNT_AUTHORIZATION,
          'content-type': 'application/json',
        })
        builder.jsonBody(command)
      })
      .willRespondWith(201, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(CHECKOUT_BODY)
      })
      .executeTest(async mockServer => {
        const body = await againstMock(
          mockServer,
          () => createRegistration(command),
          { signedIn: true }
        )
        expect(body.registrationId).toBe(REGISTRATION_ID)
      })
  })

  it('POST /api/v1/registration/{id}/checkout returns the open Checkout page again', async () => {
    const pact = createPact()
    const path = `${API_ROUTES.registration}/${REGISTRATION_ID}/checkout`

    await pact
      .addInteraction()
      .given('a competitor with an unpaid sign-up')
      .uponReceiving('a request to return to the payment page')
      .withRequest('POST', path, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(CHECKOUT_BODY)
      })
      .executeTest(async mockServer => {
        const body = await againstMock(
          mockServer,
          () => resumeCheckout(REGISTRATION_ID),
          { signedIn: true }
        )
        expect(body.registrationId).toBe(REGISTRATION_ID)
      })
  })

  it("GET /api/v1/registration/me lists the competitor's own sign-ups", async () => {
    const pact = createPact()
    const path = `${API_ROUTES.registration}/me`

    await pact
      .addInteraction()
      .given('a competitor with an unpaid sign-up')
      .uponReceiving("a request for the competitor's sign-ups")
      .withRequest('GET', path, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(
          eachLike({
            id: ID,
            competitionId: string(COMPETITION_ID),
            competitionSlug: string('pact-sign-up'),
            competitionName: string('Pact Sign-Up Competition'),
            competitionDate: regex(
              String.raw`^\d{4}-\d{2}-\d{2}$`,
              '2026-06-27'
            ),
            division: DIVISION_BODY,
            status: STATUS,
            amountCents: integer(2500),
            currency: string('EUR'),
            paymentStatus: regex('PENDING|PAID|FAILED', 'PENDING'),
            holdExpiresAt: INSTANT,
            refundableUntil: INSTANT,
          })
        )
      })
      .executeTest(async mockServer => {
        const registrations = await againstMock(
          mockServer,
          () => getOwnRegistrations(),
          { signedIn: true }
        )
        expect(registrations.length).toBeGreaterThan(0)
      })
  })

  it('GET /api/v1/competition/{id}/competitor lists confirmed competitors by division', async () => {
    const pact = createPact()
    const path = `${API_ROUTES.competitions}/${COMPETITION_ID}/competitor`

    await pact
      .addInteraction()
      .given('a competition with a confirmed competitor')
      .uponReceiving('a request for the public competitor list')
      .withRequest('GET', path)
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody(
          eachLike({
            divisionId: string(DIVISION_ID),
            competitors: eachLike({
              displayName: string('Aoife Byrne'),
              academy: string('Team X'),
              affiliation: string('Alliance'),
            }),
          })
        )
      })
      .executeTest(async mockServer => {
        const divisions = await againstMock(mockServer, () =>
          getCompetitionCompetitors(COMPETITION_ID)
        )
        expect(divisions.length).toBeGreaterThan(0)
      })
  })

  it('POST /api/v1/registration/{id}/cancel cancels a confirmed sign-up and says what was refunded', async () => {
    const pact = createPact()
    const path = `${API_ROUTES.registration}/${REGISTRATION_ID}/cancel`

    await pact
      .addInteraction()
      .given('a competitor with a confirmed sign-up and another division open')
      .uponReceiving('a request to cancel a confirmed sign-up')
      .withRequest('POST', path, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          refunded: boolean(true),
          refundAmountCents: integer(2500),
          refundStatus: regex('PENDING|REFUNDED|FAILED', 'REFUNDED'),
        })
      })
      .executeTest(async mockServer => {
        const body = await againstMock(
          mockServer,
          () => cancelRegistration(REGISTRATION_ID),
          { signedIn: true }
        )
        expect(body.refunded).toBe(true)
      })
  })

  it('PUT /api/v1/registration/{id}/division moves a confirmed sign-up', async () => {
    const pact = createPact()
    const path = `${API_ROUTES.registration}/${REGISTRATION_ID}/division`

    await pact
      .addInteraction()
      .given('a competitor with a confirmed sign-up and another division open')
      .uponReceiving(
        'a request to move a confirmed sign-up to another division'
      )
      .withRequest('PUT', path, builder => {
        builder.headers({
          Authorization: ACCOUNT_AUTHORIZATION,
          'Content-Type': 'application/json',
        })
        builder.jsonBody({
          divisionId: OTHER_DIVISION_ID,
        } satisfies ChangeDivisionCommand)
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          id: ID,
          competitionId: string(COMPETITION_ID),
          division: { ...DIVISION_BODY, id: string(OTHER_DIVISION_ID) },
          status: regex('CONFIRMED', 'CONFIRMED'),
          amountCents: integer(2500),
          refundableUntil: INSTANT,
        })
      })
      .executeTest(async mockServer => {
        const body = await againstMock(
          mockServer,
          () =>
            changeRegistrationDivision(REGISTRATION_ID, {
              divisionId: OTHER_DIVISION_ID,
            }),
          { signedIn: true }
        )
        expect(body.id).toBe(REGISTRATION_ID)
      })
  })
})
