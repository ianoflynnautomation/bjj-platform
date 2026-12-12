import { signInAsStaff } from '@/testing/staff-session'
import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { PaymentsTestIds } from '@/constants/organisationDataTestIds'
import AdminPaymentsPage from '@/pages/AdminPaymentsPage'
import {
  createPayee,
  createPaymentSettings,
} from '@/testing/factories/location.factory'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import type { SwitchPaymentModeCommand } from '@/types/organisation'

const copy = uiContent.payments
const PAYMENTS = testApiUrl(`${API_ROUTES.organisationAdmin}/payments`)

const assign = vi.fn<(url: string) => void>()

function renderPage(): ReturnType<typeof renderWithProviders> {
  return renderWithProviders(<AdminPaymentsPage />, {
    initialRoutes: [paths.adminPayments.path],
    featureFlags: { Competitions: true, Merch: true },
  })
}

describe('AdminPaymentsPage', () => {
  beforeEach(() => {
    assign.mockReset()
    vi.stubGlobal('location', { href: window.location.href, assign })
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  // #9120
  it('given an owner with nothing connected, when they connect the central account, then they see the 0% fee and are sent to Stripe onboarding', async () => {
    signInAsStaff('OWNER')
    const started: unknown[] = []
    server.use(
      http.get(PAYMENTS, () => HttpResponse.json(createPaymentSettings())),
      http.post(`${PAYMENTS}/onboarding`, async ({ request }) => {
        started.push(await request.json())
        return HttpResponse.json({
          url: 'https://connect.stripe.com/setup/s/acct_1/abc',
        })
      })
    )
    const { user } = renderPage()

    expect(
      await screen.findByRole('heading', { name: copy.heading })
    ).toBeInTheDocument()
    expect(await screen.findByTestId(PaymentsTestIds.FEE)).toHaveTextContent(
      '0%'
    )
    expect(screen.getByTestId(PaymentsTestIds.MODE)).toHaveTextContent(
      copy.mode.CENTRAL
    )
    const central = screen.getAllByTestId(PaymentsTestIds.PAYEE)[0]
    expect(
      within(central).getByTestId(PaymentsTestIds.PAYEE_STATE)
    ).toHaveTextContent(copy.states.NOT_CONNECTED)

    await user.click(
      within(central).getByRole('button', { name: copy.connect })
    )

    await waitFor(() => {
      expect(assign).toHaveBeenCalledWith(
        'https://connect.stripe.com/setup/s/acct_1/abc'
      )
    })
    expect(started).toEqual([{ locationId: null }])
  })

  // #9120
  it('given onboarding started but not finished, then the account waits for Stripe and offers to continue', async () => {
    signInAsStaff('OWNER')
    server.use(
      http.get(PAYMENTS, () =>
        HttpResponse.json(
          createPaymentSettings({ central: createPayee({ state: 'PENDING' }) })
        )
      )
    )
    renderPage()

    const central = (await screen.findAllByTestId(PaymentsTestIds.PAYEE))[0]
    expect(
      within(central).getByTestId(PaymentsTestIds.PAYEE_STATE)
    ).toHaveTextContent(copy.states.PENDING)
    expect(
      within(central).getByRole('button', { name: copy.resume })
    ).toBeInTheDocument()
  })

  // #9120
  it('given a connected central account, then it shows as connected with no connect button', async () => {
    signInAsStaff('OWNER')
    server.use(
      http.get(PAYMENTS, () =>
        HttpResponse.json(
          createPaymentSettings({
            central: createPayee({
              name: 'BJJ Éire',
              state: 'CONNECTED',
              stripeAccountId: 'acct_central',
            }),
          })
        )
      )
    )
    renderPage()

    const central = (await screen.findAllByTestId(PaymentsTestIds.PAYEE))[0]
    expect(
      within(central).getByTestId(PaymentsTestIds.PAYEE_STATE)
    ).toHaveTextContent(copy.states.CONNECTED)
    expect(
      within(central).queryByRole('button', { name: copy.connect })
    ).not.toBeInTheDocument()
  })

  // #9120
  it('refuses to leave for an onboarding address that is not Stripe', async () => {
    signInAsStaff('OWNER')
    server.use(
      http.get(PAYMENTS, () => HttpResponse.json(createPaymentSettings())),
      http.post(`${PAYMENTS}/onboarding`, () =>
        HttpResponse.json({ url: 'https://evil.example/setup' })
      )
    )
    const { user } = renderPage()

    const central = (await screen.findAllByTestId(PaymentsTestIds.PAYEE))[0]
    await user.click(
      within(central).getByRole('button', { name: copy.connect })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.errors.notStripe
    )
    expect(assign).not.toHaveBeenCalled()
  })

  // #9123
  it('given per-location payments, when a location has no connected account, then the owner is told it cannot sell', async () => {
    signInAsStaff('OWNER')
    server.use(
      http.get(PAYMENTS, () =>
        HttpResponse.json(
          createPaymentSettings({
            mode: 'PER_LOCATION',
            locations: [
              createPayee({
                locationId: 'cccccccccccccccccccccccc',
                name: 'Cork Gym',
                sellingBlocked: true,
                locationState: 'OPEN',
              }),
            ],
          })
        )
      )
    )
    renderPage()

    expect(
      await screen.findByTestId(PaymentsTestIds.BLOCKED)
    ).toHaveTextContent(copy.blocked.replace('{location}', 'Cork Gym'))
  })

  // #9125
  it('given an owner, when they switch to per-location accounts, then the switch waits for their confirmation and sends it', async () => {
    signInAsStaff('OWNER')
    const sent: SwitchPaymentModeCommand[] = []
    let settings = createPaymentSettings({ version: 4 })
    server.use(
      http.get(PAYMENTS, () => HttpResponse.json(settings)),
      http.put(`${PAYMENTS}/mode`, async ({ request }) => {
        const command = (await request.json()) as SwitchPaymentModeCommand
        sent.push(command)
        settings = createPaymentSettings({ mode: command.mode, version: 5 })
        return HttpResponse.json(settings)
      })
    )
    const { user } = renderPage()

    const form = await screen.findByTestId(PaymentsTestIds.SWITCH_FORM)
    expect(form).toHaveTextContent(
      copy.switch.blockedWarning.replace('{locations}', 'BJJ Éire')
    )
    const submit = within(form).getByRole('button', {
      name: copy.switch.submit,
    })
    expect(submit).toBeDisabled()

    await user.click(within(form).getByLabelText(copy.switch.confirm))
    await user.click(submit)

    expect(await screen.findByRole('status')).toHaveTextContent(
      copy.switch.saved
    )
    expect(sent).toEqual([{ mode: 'PER_LOCATION', confirm: true, version: 4 }])
    expect(screen.getByTestId(PaymentsTestIds.MODE)).toHaveTextContent(
      copy.mode.PER_LOCATION
    )
  })

  // #9120: payment accounts are the owner's (FR-001a)
  it('given a manager, then the page is not allowed', async () => {
    signInAsStaff('MANAGER')
    renderPage()

    expect(
      await screen.findByTestId(AdminTestIds.NOT_ALLOWED)
    ).toBeInTheDocument()
  })
})
