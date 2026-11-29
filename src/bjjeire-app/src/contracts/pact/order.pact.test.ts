import { MatchersV3 } from '@pact-foundation/pact'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { createPact } from './pact-setup'

const { like, eachLike, integer, string, regex, boolean } = MatchersV3

// Ids and the key are fixed by the provider states in PactProviderVerificationIT.
const PRODUCT_ID = '0123456789abcdef0123dddd'
const ORDER_ID = '0123456789abcdef0123ffff'
// The provider verification's stub decoder turns this bearer value into the signed-in account holder.
const ACCOUNT_AUTHORIZATION = regex('^Bearer .+$', 'Bearer competitor-token')
const ACCOUNT_ORDERS = `${API_ROUTES.account}/orders`

const SIZE = regex('^(XS|S|M|L|XL|XXL)$', 'M')
const KIND = regex('^(RASHGUARD|SHORTS|T_SHIRT)$', 'RASHGUARD')
const STATUS = regex(
  '^(AWAITING_PAYMENT|CONFIRMED|DISPATCHED|EXPIRED|REFUNDED)$',
  'CONFIRMED'
)
const INSTANT = regex(
  String.raw`^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$`,
  '2026-05-31T00:30:00Z'
)

describe('Pact - Order consumer contract', () => {
  // #6006: the checkout shows the flat fee before paying.
  it('GET /api/v1/order/delivery returns the delivery fee and where BJJ Éire delivers', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the shop charges for delivery')
      .uponReceiving('a request for the delivery fee')
      .withRequest('GET', `${API_ROUTES.orders}/delivery`)
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          deliveryFeeCents: integer(650),
          currency: string('EUR'),
          countries: eachLike(string('IE')),
        })
      })
      .executeTest(async mockServer => {
        const response = await fetch(
          `${mockServer.url}${API_ROUTES.orders}/delivery`
        )
        expect(response.ok).toBe(true)
      })
  })

  // #6005 #6006 #6012: a guest checkout, with no token.
  it('POST /api/v1/order holds the basket and returns the Stripe Checkout page, with no key', async () => {
    const pact = createPact()
    const command = {
      lines: [
        {
          productId: PRODUCT_ID,
          sizeId: 'M',
          quantity: 1,
          unitPriceCents: 4500,
        },
      ],
      email: 'pact@example.test',
      address: {
        name: 'Pact Shopper',
        line1: '1 Shop Street',
        line2: null,
        town: 'Galway',
        county: 'Galway',
        postcode: 'H91 E2K3',
        country: 'IE',
        phone: null,
      },
      deliveryCents: 0,
      acceptTerms: true,
    }

    await pact
      .addInteraction()
      .given('a published product exists')
      .uponReceiving('a guest checkout')
      .withRequest('POST', API_ROUTES.orders, builder => {
        builder.headers({ 'Content-Type': 'application/json' })
        builder.jsonBody(command)
      })
      .willRespondWith(201, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          orderId: string(ORDER_ID),
          orderNumber: regex('^BJE-\\d{8}-[A-Z2-7]{6}$', 'BJE-20260531-ABCDEF'),
          checkoutUrl: string('https://checkout.stripe.com/c/pay/cs_test_1'),
          holdExpiresAt: INSTANT,
          totalCents: integer(4500),
        })
      })
      .executeTest(async mockServer => {
        const response = await fetch(`${mockServer.url}${API_ROUTES.orders}`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(command),
        })
        expect(response.status).toBe(201)
      })
  })

  // #7009: read through the account it is linked to; no key exists any more (ADR-0019).
  it('GET /api/v1/account/orders/{id} returns an order linked to the signed-in account', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('an account holder with a confirmed order is signed in')
      .uponReceiving('a request for one of the account holder orders')
      .withRequest('GET', `${ACCOUNT_ORDERS}/${ORDER_ID}`, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          id: string(ORDER_ID),
          number: regex('^BJE-\\d{8}-[A-Z2-7]{6}$', 'BJE-20260531-ABCDEF'),
          status: STATUS,
          lines: eachLike({
            productId: string(PRODUCT_ID),
            productName: string('Pact Rashguard'),
            kind: KIND,
            sizeId: SIZE,
            quantity: integer(1),
            unitPriceCents: integer(4500),
            lineCents: integer(4500),
          }),
          itemsCents: integer(4500),
          deliveryCents: integer(650),
          totalCents: integer(5150),
          currency: string('EUR'),
          email: string('pact@example.test'),
          address: like({
            name: string('Pact Shopper'),
            line1: string('1 Shop Street'),
            town: string('Galway'),
            county: string('Galway'),
            country: string('IE'),
          }),
          createdAt: INSTANT,
          paidAt: INSTANT,
          canResumePayment: boolean(false),
        })
      })
      .executeTest(async mockServer => {
        const response = await fetch(
          `${mockServer.url}${ACCOUNT_ORDERS}/${ORDER_ID}`,
          { headers: { Authorization: 'Bearer competitor-token' } }
        )
        expect(response.ok).toBe(true)
      })
  })

  // #7008
  it('GET /api/v1/account/orders lists the signed-in account holder orders', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('an account holder with a confirmed order is signed in')
      .uponReceiving('a request for the account holder orders')
      .withRequest('GET', ACCOUNT_ORDERS, builder => {
        builder.headers({ Authorization: ACCOUNT_AUTHORIZATION })
        builder.query({ page: '1', pageSize: '100' })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          data: eachLike({
            id: string(ORDER_ID),
            number: regex('^BJE-\\d{8}-[A-Z2-7]{6}$', 'BJE-20260531-ABCDEF'),
            createdAt: INSTANT,
            status: STATUS,
            itemCount: integer(1),
            totalCents: integer(5150),
            currency: string('EUR'),
            canResumePayment: boolean(false),
          }),
          pagination: like({ totalItems: integer(1), currentPage: integer(1) }),
        })
      })
      .executeTest(async mockServer => {
        const response = await fetch(
          `${mockServer.url}${ACCOUNT_ORDERS}?page=1&pageSize=100`,
          { headers: { Authorization: 'Bearer competitor-token' } }
        )
        expect(response.ok).toBe(true)
      })
  })

  // #7011: the return page asks by session id; an unknown one is the same 404 as any missing resource.
  it('GET /api/v1/order/checkout-status answers 404 for an unknown session', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .uponReceiving('a checkout status request for an unknown session')
      .withRequest('GET', `${API_ROUTES.orders}/checkout-status`, builder => {
        builder.query({ session: 'cs_test_unknown' })
      })
      // The status only: the problem document's shape is owned by the API's own tests.
      .willRespondWith(404)
      .executeTest(async mockServer => {
        const response = await fetch(
          `${mockServer.url}${API_ROUTES.orders}/checkout-status?session=cs_test_unknown`
        )
        expect(response.status).toBe(404)
      })
  })
})
