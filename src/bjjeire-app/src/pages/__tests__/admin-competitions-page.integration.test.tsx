import { STAFF_TOKEN } from '@/testing/factories/staff.factory'
import { seedPasskeySignIn, signInAsStaff } from '@/testing/staff-session'
import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, it, expect, vi } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { uiContent } from '@/config/ui-content'
import { CompetitionAdminTestIds } from '@/constants/competitionDataTestIds'
import {
  createCompetition,
  createCompetitionSummary,
} from '@/testing/factories/competition.factory'
import {
  createLocation,
  createPaginatedLocations,
} from '@/testing/factories/location.factory'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  ADMIN_EDIT_PROBE,
  renderAdminCompetitionsPage,
  seedAdminCompetitions,
  seedCreate,
} from '@/features/competition-admin/testing/competition-admin-test-helpers'

const signIn = uiContent.staff.signIn

const { mockGetPasskey } = vi.hoisted(() => ({
  mockGetPasskey: vi.fn<() => Promise<Record<string, unknown>>>(),
}))

// jsdom has no WebAuthn: the device's answer is faked; the API's check is the IT's (#9101).
vi.mock('@/lib/webauthn', () => ({
  passkeysSupported: (): boolean => true,
  getPasskey: mockGetPasskey,
  createPasskey: vi.fn(),
}))

const { form, validation } = uiContent.competitionAdmin

function signedIn(): void {
  signInAsStaff()
}

afterEach(() => {
  vi.clearAllMocks()
})

describe('AdminCompetitionsPage', () => {
  // #5004: the screens ask for the organiser's sign-in and load nothing without it.
  it('given nobody is signed in, when the page opens, then it asks for the organiser sign-in and requests no competitions', async () => {
    const list = seedAdminCompetitions([createCompetitionSummary()])
    renderAdminCompetitionsPage()

    expect(
      await screen.findByRole('heading', { name: signIn.heading })
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionAdminTestIds.FORM)
    ).not.toBeInTheDocument()
    expect(list.calls).toHaveLength(0)
  })

  // #9101
  it('given nobody is signed in, when the staff member signs in with a passkey, then every competition is listed with its status, drafts included', async () => {
    const list = seedAdminCompetitions([
      createCompetitionSummary({
        id: 'draft-id',
        name: 'BjjEire',
        status: 'DRAFT',
      }),
      createCompetitionSummary({
        name: 'Winter Open',
        status: 'PUBLISHED',
      }),
    ])
    mockGetPasskey.mockResolvedValue({ id: 'credential-1' })
    const { answers } = seedPasskeySignIn()
    const { user } = renderAdminCompetitionsPage()

    await user.click(
      await screen.findByRole('button', { name: signIn.passkey })
    )

    const items = await screen.findAllByTestId(
      CompetitionAdminTestIds.LIST_ITEM
    )
    expect(items).toHaveLength(2)
    expect(items[0]).toHaveTextContent('BjjEire')
    expect(
      within(items[0]).getByTestId(CompetitionAdminTestIds.LIST_ITEM_STATUS)
    ).toHaveTextContent('Draft')
    expect(
      within(items[0]).getByRole('link', { name: /edit.*bjjeire/i })
    ).toHaveAttribute('href', '/admin/competitions/draft-id')
    expect(items[1]).toHaveTextContent('Published')
    expect(answers).toEqual([
      { ceremonyId: 'ceremony-1', credential: { id: 'credential-1' } },
    ])
    expect(list.authorization).toEqual([`Bearer ${STAFF_TOKEN}`])
  })

  it('given the passkey prompt is closed without signing in, when it fails, then the staff member is told and can retry', async () => {
    seedPasskeySignIn()
    mockGetPasskey.mockRejectedValue(new Error('NotAllowedError'))
    const { user } = renderAdminCompetitionsPage()

    await user.click(
      await screen.findByRole('button', { name: signIn.passkey })
    )

    expect(await screen.findByRole('alert')).toHaveTextContent(signIn.failed)
    expect(screen.getByRole('button', { name: signIn.passkey })).toBeEnabled()
  })

  it('given a signed-in organiser, when they submit an empty form, then each missing field is named and nothing is sent', async () => {
    signedIn()
    seedAdminCompetitions([])
    const created = seedCreate(() => createCompetition())
    const { user } = renderAdminCompetitionsPage()

    await user.click(
      await screen.findByRole('button', {
        name: uiContent.competitionAdmin.create.submit,
      })
    )

    expect(await screen.findByText(validation.nameRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.slugRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.dateRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.venueNameRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.feeInvalid)).toBeInTheDocument()
    expect(screen.getByText(validation.opensAtRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.closesAtRequired)).toBeInTheDocument()
    expect(screen.getByLabelText(form.name)).toHaveAccessibleDescription(
      validation.nameRequired
    )
    expect(screen.getByLabelText(form.name)).toBeInvalid()
    expect(created.calls).toHaveLength(0)
  })

  // #5001
  it('given a signed-in organiser, when they save a competition with name, date, venue, fee, window and a division, then it is sent as cents and UTC instants and they land on its edit page', async () => {
    signedIn()
    seedAdminCompetitions([])
    const created = seedCreate(command =>
      createCompetition({ ...command, id: 'new-id', status: 'DRAFT' })
    )
    const { user } = renderAdminCompetitionsPage()

    await user.type(await screen.findByLabelText(form.name), 'BjjEire')
    await user.type(screen.getByLabelText(form.slug), 'bjjeire')
    await user.type(screen.getByLabelText(form.date), '2026-06-27')
    await user.type(screen.getByLabelText(form.venueName), 'National Arena')
    await user.type(screen.getByLabelText(form.venueAddress), '1 Main Street')
    await user.type(screen.getByLabelText(form.entryFee), '25')
    await user.type(screen.getByLabelText(form.opensAt), '2026-06-01T10:00')
    await user.type(screen.getByLabelText(form.closesAt), '2026-06-20T21:00')
    await user.click(screen.getByRole('checkbox', { name: 'Gi' }))
    await user.click(screen.getByRole('checkbox', { name: 'Male' }))
    await user.click(screen.getByRole('checkbox', { name: 'Adult' }))
    await user.click(screen.getByRole('checkbox', { name: 'White' }))
    await user.type(
      screen.getByLabelText(uiContent.competitionAdmin.divisions.weightClasses),
      '-76 kg'
    )
    await user.click(screen.getByTestId(CompetitionAdminTestIds.GENERATE))
    await user.click(
      screen.getByRole('button', {
        name: uiContent.competitionAdmin.create.submit,
      })
    )

    expect(await screen.findByTestId(ADMIN_EDIT_PROBE)).toBeInTheDocument()
    expect(created.calls).toEqual([
      {
        slug: 'bjjeire',
        locationId: 'bbbbbbbbbbbbbbbbbbbbbbbb',
        name: 'BjjEire',
        description: null,
        date: '2026-06-27',
        venue: { venue: 'National Arena', address: '1 Main Street' },
        entryFeeCents: 2500,
        registrationOpensAt: '2026-06-01T09:00:00.000Z',
        registrationClosesAt: '2026-06-20T20:00:00.000Z',
        competitorLimit: null,
        divisions: [
          {
            discipline: 'GI',
            gender: 'MALE',
            ageCategory: 'ADULT',
            belt: 'WHITE',
            weightClass: '-76 kg',
          },
        ],
      },
    ])
    expect(created.authorization).toEqual([`Bearer ${STAFF_TOKEN}`])
  })

  // #9111, #9113: the competition belongs to the chosen location and its window is that zone.
  it('given two locations, when the organiser hosts the competition in New York, then the close is that clock', async () => {
    signedIn()
    seedAdminCompetitions([])
    const newYork = 'cccccccccccccccccccccccc'
    server.use(
      http.get(testApiUrl(`${API_ROUTES.organisationAdmin}/location`), () =>
        HttpResponse.json(
          createPaginatedLocations([
            createLocation(),
            createLocation({
              id: newYork,
              name: 'New York Open',
              timeZone: 'America/New_York',
              currency: 'USD',
              address: {
                street: '1 Main Street',
                postcode: '10001',
                city: 'New York',
                region: 'NY',
                country: 'US',
              },
            }),
          ])
        )
      )
    )
    const created = seedCreate(command =>
      createCompetition({ ...command, id: 'new-id', status: 'DRAFT' })
    )
    const { user } = renderAdminCompetitionsPage()

    const location = await screen.findByLabelText(form.location)
    await screen.findByRole('option', { name: 'New York Open' })
    await user.selectOptions(location, 'New York Open')
    const opens = 'Registration opens (America/New_York)'
    const closes = 'Registration closes (America/New_York)'
    await user.type(screen.getByLabelText(form.name), 'BjjEire')
    await user.type(screen.getByLabelText(form.slug), 'bjjeire')
    await user.type(screen.getByLabelText(form.date), '2026-06-15')
    await user.type(screen.getByLabelText(form.venueName), 'National Arena')
    await user.type(
      screen.getByLabelText(
        form.entryFeeInCurrency.replace('{currency}', 'USD')
      ),
      '25'
    )
    await user.type(screen.getByLabelText(opens), '2026-06-01T08:00')
    await user.type(screen.getByLabelText(closes), '2026-06-15T23:00')
    await user.click(screen.getByRole('checkbox', { name: 'Gi' }))
    await user.click(screen.getByRole('checkbox', { name: 'Male' }))
    await user.click(screen.getByRole('checkbox', { name: 'Adult' }))
    await user.click(screen.getByRole('checkbox', { name: 'White' }))
    await user.type(
      screen.getByLabelText(uiContent.competitionAdmin.divisions.weightClasses),
      '-76 kg'
    )
    await user.click(screen.getByTestId(CompetitionAdminTestIds.GENERATE))
    await user.click(
      screen.getByRole('button', {
        name: uiContent.competitionAdmin.create.submit,
      })
    )

    expect(await screen.findByTestId(ADMIN_EDIT_PROBE)).toBeInTheDocument()
    expect(created.calls[0]?.locationId).toBe(newYork)
    expect(created.calls[0]?.registrationOpensAt).toBe(
      '2026-06-01T12:00:00.000Z'
    )
    expect(created.calls[0]?.registrationClosesAt).toBe(
      '2026-06-16T03:00:00.000Z'
    )
  })

  it('given the API refuses the slug, when the organiser saves, then the reason is shown and they stay on the form', async () => {
    signedIn()
    seedAdminCompetitions([])
    const { server } = await import('@/testing/msw/server')
    const { http, HttpResponse } = await import('msw')
    const { COMPETITIONS_API } =
      await import('@/features/competition-admin/testing/competition-admin-test-helpers')
    server.use(
      http.post(COMPETITIONS_API, () =>
        HttpResponse.json(
          {
            type: 'urn:bjjeire:conflict',
            detail: 'Another competition already uses this slug.',
          },
          { status: 409 }
        )
      )
    )
    vi.spyOn(console, 'error').mockImplementation(() => {})
    const { user } = renderAdminCompetitionsPage()

    await user.type(await screen.findByLabelText(form.name), 'BjjEire')
    await user.type(screen.getByLabelText(form.slug), 'bjjeire')
    await user.type(screen.getByLabelText(form.date), '2026-06-27')
    await user.type(screen.getByLabelText(form.venueName), 'National Arena')
    await user.type(screen.getByLabelText(form.entryFee), '25')
    await user.type(screen.getByLabelText(form.opensAt), '2026-06-01T10:00')
    await user.type(screen.getByLabelText(form.closesAt), '2026-06-20T21:00')
    await user.click(
      screen.getByRole('button', {
        name: uiContent.competitionAdmin.create.submit,
      })
    )

    await waitFor(() =>
      expect(
        screen.getByTestId(CompetitionAdminTestIds.FORM_ERROR)
      ).toHaveTextContent('Another competition already uses this slug.')
    )
    expect(screen.queryByTestId(ADMIN_EDIT_PROBE)).not.toBeInTheDocument()
  })
})
