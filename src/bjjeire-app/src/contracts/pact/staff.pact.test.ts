import { MatchersV3 } from '@pact-foundation/pact'
import { afterEach, describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import {
  getStaffLogins,
  getSupportGrants,
  inviteStaff,
  updateStaff,
} from '@/features/staff/api/staff-api'
import {
  hasAdminSession,
  redeemSignInLink,
  requestSignInLink,
  resetAdminSessionForTests,
} from '@/lib/staff-auth'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'
import type { InviteStaffCommand, UpdateStaffCommand } from '@/types/staff'
import { againstMock, createPact } from './pact-setup'

const { boolean, constrainedArrayLike, eachLike, integer, regex, string } =
  MatchersV3

// Ids and the link token are fixed by the provider states in PactProviderVerificationIT.
const COACH_LOGIN_ID = '5af000000000000000000003'
const LINK_TOKEN = 'pact-sign-in-link'

const STAFF_AUTHORIZATION = regex('^Bearer .+$', 'Bearer staff-token')
const ID = regex('^[0-9a-f]{24}$', COACH_LOGIN_ID)
const ROLE = regex('^(OWNER|MANAGER|COACH|FRONT_DESK)$', 'COACH')
const STATE = regex('^(INVITED|ACTIVE|REMOVED)$', 'ACTIVE')
const INSTANT = regex(
  String.raw`^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$`,
  '2026-05-31T00:15:00Z'
)

const COACH_LOGIN = {
  id: ID,
  email: string('coach@example.test'),
  displayName: string('Colm Coach'),
  role: ROLE,
  locationIds: eachLike(string(BOOTSTRAP_LOCATION_ID)),
  state: STATE,
  createdAt: INSTANT,
  version: integer(0),
}

describe('Pact - Staff sign-in consumer contract', () => {
  afterEach(() => {
    resetAdminSessionForTests()
  })

  // #9101: the answer never says whether the email is staff.
  it('POST /api/v1/staff/session/link accepts a request for a sign-in link', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the organisation has staff')
      .uponReceiving('a request for a staff sign-in link')
      .withRequest('POST', `${API_ROUTES.staffSession}/link`, builder => {
        builder.headers({ 'Content-Type': 'application/json' })
        builder.jsonBody({ email: 'nobody@example.test' })
      })
      .willRespondWith(202)
      .executeTest(async mockServer => {
        await againstMock(mockServer, () =>
          requestSignInLink('nobody@example.test')
        )
      })
  })

  // #9101: the mailed link signs in; the refresh token is only ever in the cookie.
  it('POST /api/v1/staff/session/link/redeem returns the staff session', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the owner was mailed a sign-in link')
      .uponReceiving('a staff sign-in with a mailed link')
      .withRequest(
        'POST',
        `${API_ROUTES.staffSession}/link/redeem`,
        builder => {
          builder.headers({ 'Content-Type': 'application/json' })
          builder.jsonBody({ token: LINK_TOKEN })
        }
      )
      .willRespondWith(200, builder => {
        builder.headers({
          'content-type': 'application/json',
          'Set-Cookie': regex('^bjj_staff_refresh=.+', 'bjj_staff_refresh=x'),
        })
        builder.jsonBody({
          accessToken: string('header.payload.signature'),
          expiresAt: INSTANT,
          staff: {
            id: ID,
            email: string('owner@example.test'),
            displayName: string('Olive Owner'),
            role: ROLE,
            // Empty for an owner: every location.
            locationIds: constrainedArrayLike(
              string(BOOTSTRAP_LOCATION_ID),
              0,
              100,
              1
            ),
            support: boolean(false),
          },
        })
      })
      .executeTest(async mockServer => {
        const signedIn = await againstMock(mockServer, () =>
          redeemSignInLink(LINK_TOKEN)
        )
        expect(signedIn).toBe(true)
      })
  })

  // #9101: an admin page opened with no sign-in to continue asks for one.
  it('POST /api/v1/staff/session/refresh without the cookie is 401', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the organisation has staff')
      .uponReceiving('a staff session refresh with no cookie')
      .withRequest('POST', `${API_ROUTES.staffSession}/refresh`)
      .willRespondWith(401)
      .executeTest(async mockServer => {
        const signedIn = await againstMock(mockServer, () => hasAdminSession())
        expect(signedIn).toBe(false)
      })
  })
})

describe('Pact - Staff administration consumer contract', () => {
  // #9101: the owner's staff list.
  it('GET /api/v1/staff/admin/login returns a page of staff', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the organisation has staff')
      .uponReceiving('a request for the staff list')
      .withRequest('GET', API_ROUTES.staffAdminLogins, builder => {
        builder.query({ page: '1', pageSize: '100' })
        builder.headers({ Authorization: STAFF_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          data: eachLike({
            id: ID,
            email: string('coach@example.test'),
            displayName: string('Colm Coach'),
            role: ROLE,
            state: STATE,
            version: integer(0),
          }),
        })
      })
      .executeTest(async mockServer => {
        const page = await againstMock(mockServer, () => getStaffLogins(), {
          staff: true,
        })
        expect(page.data[0]?.role).toBe('COACH')
      })
  })

  // #9101: an invitation names a role and, for every role but owner, its locations.
  it('POST /api/v1/staff/admin/login invites a person', async () => {
    const pact = createPact()
    const command = {
      email: 'new.coach@example.test',
      displayName: 'Nora Coach',
      role: 'COACH',
      locationIds: [BOOTSTRAP_LOCATION_ID],
    } satisfies InviteStaffCommand

    await pact
      .addInteraction()
      .given('the organisation has staff')
      .uponReceiving('an invitation for a coach')
      .withRequest('POST', API_ROUTES.staffAdminLogins, builder => {
        builder.headers({
          Authorization: STAFF_AUTHORIZATION,
          'Content-Type': 'application/json',
        })
        builder.jsonBody(command)
      })
      .willRespondWith(201, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({ ...COACH_LOGIN, state: 'INVITED' })
      })
      .executeTest(async mockServer => {
        const invited = await againstMock(
          mockServer,
          () => inviteStaff(command),
          { staff: true }
        )
        expect(invited.state).toBe('INVITED')
      })
  })

  // #9105: a change sends the version last read.
  it('PUT /api/v1/staff/admin/login/{id} changes a role', async () => {
    const pact = createPact()
    const command = {
      displayName: 'Colm Coach',
      role: 'MANAGER',
      locationIds: [BOOTSTRAP_LOCATION_ID],
      version: 0,
    } satisfies UpdateStaffCommand

    await pact
      .addInteraction()
      .given('the organisation has staff')
      .uponReceiving('a change of a staff role')
      .withRequest(
        'PUT',
        `${API_ROUTES.staffAdminLogins}/${COACH_LOGIN_ID}`,
        builder => {
          builder.headers({
            Authorization: STAFF_AUTHORIZATION,
            'Content-Type': 'application/json',
          })
          builder.jsonBody(command)
        }
      )
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          ...COACH_LOGIN,
          role: 'MANAGER',
          version: integer(1),
        })
      })
      .executeTest(async mockServer => {
        const updated = await againstMock(
          mockServer,
          () => updateStaff(COACH_LOGIN_ID, command),
          { staff: true }
        )
        expect(updated.role).toBe('MANAGER')
      })
  })

  // #9106: the owner sees the support access given, and whether it still works.
  it('GET /api/v1/staff/admin/support-grant returns the support access given', async () => {
    const pact = createPact()

    await pact
      .addInteraction()
      .given('the owner gave support access')
      .uponReceiving('a request for the support access given')
      .withRequest('GET', API_ROUTES.staffAdminSupportGrants, builder => {
        builder.query({ page: '1', pageSize: '100' })
        builder.headers({ Authorization: STAFF_AUTHORIZATION })
      })
      .willRespondWith(200, builder => {
        builder.headers({ 'content-type': 'application/json' })
        builder.jsonBody({
          data: eachLike({
            id: ID,
            operatorEmail: string('operator@platform.test'),
            reason: string('Stripe setup'),
            startsAt: INSTANT,
            endsAt: INSTANT,
            live: boolean(true),
          }),
        })
      })
      .executeTest(async mockServer => {
        const page = await againstMock(mockServer, () => getSupportGrants(), {
          staff: true,
        })
        expect(page.data[0]?.live).toBe(true)
      })
  })
})
