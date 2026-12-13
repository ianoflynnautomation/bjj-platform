import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import {
  LAZY_PAGE,
  renderAdminRoute,
  seedCompetitionSummary,
  seedOrderSummary,
} from '@/features/admin/testing/admin-test-helpers'
import { createOrderAdminSummary } from '@/testing/factories/order.factory'
import { createCompetitionAdminSummary } from '@/testing/factories/registration.factory'
import {
  createStaffSession,
  STAFF_TOKEN,
} from '@/testing/factories/staff.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { seedPasskeySignIn } from '@/testing/staff-session'
import type { StaffMeDto } from '@/types/staff'

const { mockGetPasskey, mockCreatePasskey } = vi.hoisted(() => ({
  mockGetPasskey: vi.fn<() => Promise<Record<string, unknown>>>(),
  mockCreatePasskey: vi.fn<() => Promise<Record<string, unknown>>>(),
}))

// jsdom has no WebAuthn: the device's answers are faked; the API's checks are the IT's (#9101).
vi.mock('@/lib/webauthn', () => ({
  passkeysSupported: (): boolean => true,
  getPasskey: mockGetPasskey,
  createPasskey: mockCreatePasskey,
}))

const signIn = uiContent.staff.signIn
const link = uiContent.staff.link
const SESSION = API_ROUTES.staffSession

function seedRedeem(staff: Partial<StaffMeDto>): { tokens: unknown[] } {
  const tokens: unknown[] = []
  server.use(
    http.post(testApiUrl(`${SESSION}/link/redeem`), async ({ request }) => {
      tokens.push(await request.json())
      return HttpResponse.json(createStaffSession(staff.role ?? 'COACH', staff))
    })
  )
  return { tokens }
}

beforeEach(() => {
  seedOrderSummary(createOrderAdminSummary())
  seedCompetitionSummary(createCompetitionAdminSummary())
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('staff sign-in page (#9101)', () => {
  // ds-allow-hardcode:end
  it('given a staff member with a passkey, when they sign in on /staff/sign-in, then they land in the admin area', async () => {
    mockGetPasskey.mockResolvedValue({ id: 'credential-1' })
    seedPasskeySignIn()
    const { user } = renderAdminRoute(paths.staffSignIn.path)

    await user.click(
      await screen.findByRole('button', { name: signIn.passkey }, LAZY_PAGE)
    )

    expect(
      await screen.findByTestId(AdminTestIds.OVERVIEW, {}, LAZY_PAGE)
    ).toBeInTheDocument()
  })

  it('given no passkey on this device, when they ask for a link, then the email is sent and the page says a link may be on its way', async () => {
    const sent: unknown[] = []
    server.use(
      http.post(testApiUrl(`${SESSION}/link`), async ({ request }) => {
        sent.push(await request.json())
        return new HttpResponse(null, { status: 202 })
      })
    )
    const { user } = renderAdminRoute(paths.staffSignIn.path)

    await user.type(
      await screen.findByLabelText(signIn.email, {}, LAZY_PAGE),
      'coach@bjjeire.test'
    )
    await user.click(screen.getByRole('button', { name: signIn.sendLink }))

    expect(
      await screen.findByTestId(StaffTestIds.SIGN_IN_LINK_SENT)
    ).toHaveTextContent(signIn.linkSent)
    expect(sent).toEqual([{ email: 'coach@bjjeire.test' }])
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('staff link page (#9101, #9106)', () => {
  // ds-allow-hardcode:end
  it('given an invitation link, when it opens, then the invitee is signed in and can add a passkey on this device', async () => {
    const { tokens } = seedRedeem({ displayName: 'Aoife', passkeys: [] })
    const answers: unknown[] = []
    server.use(
      http.post(testApiUrl(`${API_ROUTES.staffMe}/passkey/options`), () =>
        HttpResponse.json({
          ceremonyId: 'ceremony-2',
          publicKey: { challenge: 'Y2hhbGxlbmdl' },
        })
      ),
      http.post(
        testApiUrl(`${API_ROUTES.staffMe}/passkey`),
        async ({ request }) => {
          answers.push({
            body: await request.json(),
            authorization: request.headers.get('Authorization'),
          })
          return HttpResponse.json(
            {
              id: 'passkey-2',
              label: 'This device',
              createdAt: '2026-05-31T09:00:00Z',
            },
            { status: 201 }
          )
        }
      )
    )
    mockCreatePasskey.mockResolvedValue({ id: 'new-credential' })
    const { user } = renderAdminRoute(
      paths.staffSignInLink.getHref('invite-token')
    )

    expect(
      await screen.findByTestId(StaffTestIds.LINK_SIGNED_IN, {}, LAZY_PAGE)
    ).toHaveTextContent('Welcome, Aoife.')
    await user.click(screen.getByRole('button', { name: link.addPasskey }))

    expect(
      await screen.findByTestId(StaffTestIds.PASSKEY_ADDED)
    ).toHaveTextContent(link.passkeyAdded)
    expect(tokens).toEqual([{ token: 'invite-token' }])
    expect(answers).toEqual([
      {
        body: {
          ceremonyId: 'ceremony-2',
          credential: { id: 'new-credential' },
          label: 'This device',
        },
        authorization: `Bearer ${STAFF_TOKEN}`,
      },
    ])
  })

  it('given a used or expired link, when it opens, then it says the link does not work and offers the sign-in', async () => {
    server.use(
      http.post(testApiUrl(`${SESSION}/link/redeem`), () =>
        HttpResponse.json({ type: 'urn:bjjeire:unauthorized' }, { status: 401 })
      )
    )

    renderAdminRoute(paths.staffSignInLink.getHref('spent'))

    expect(
      await screen.findByTestId(StaffTestIds.LINK_INVALID, {}, LAZY_PAGE)
    ).toHaveTextContent(link.invalid)
    expect(
      screen.getByRole('link', { name: link.signInAgain })
    ).toHaveAttribute('href', paths.staffSignIn.getHref())
  })

  it('given a support link, when it opens, then the operator is signed in until the grant ends and is never offered a passkey', async () => {
    seedRedeem({
      role: 'OWNER',
      support: true,
      supportEndsAt: '2026-05-31T11:00:00Z',
      passkeys: [],
    })

    renderAdminRoute(paths.staffSignInLink.getHref('support-token'))

    await screen.findByTestId(StaffTestIds.LINK_SIGNED_IN, {}, LAZY_PAGE)
    expect(
      screen.queryByRole('button', { name: link.addPasskey })
    ).not.toBeInTheDocument()
    await waitFor(() =>
      expect(screen.getByTestId(StaffTestIds.CONTINUE)).toHaveAttribute(
        'href',
        paths.admin.getHref()
      )
    )
  })
})
