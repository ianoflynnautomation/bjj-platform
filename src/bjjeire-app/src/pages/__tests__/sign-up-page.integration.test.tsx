import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { SignUpPageTestIds } from '@/constants/registrationDataTestIds'
import {
  AccountSignInTestIds,
  CompetitorDetailsStepTestIds,
} from '@/constants/accountDataTestIds'
import {
  createDivision,
  createBjjEireCompetition,
} from '@/testing/factories/bjjeire-competition.factory'
import { createRegistrationCheckout } from '@/testing/factories/registration.factory'
import { seedBjjEireCompetition } from '@/features/bjjeire-competitions/testing/bjjeire-competitions-test-helpers'
import {
  renderSignUpPage,
  seedCreateRegistration,
  seedEligibleDivisions,
  seedEligibleDivisionsProblem,
  seedResumeCheckout,
} from '@/features/registrations/testing/registration-test-helpers'
import {
  seedOwnProfile,
  seedSaveProfile,
} from '@/features/account/testing/account-test-helpers'
import {
  createAccount,
  createBasicAccount,
} from '@/testing/factories/account.factory'
import type { BjjEireCompetitionDto } from '@/types/bjjeire-competitions'

const { accountMsal } = vi.hoisted(() => ({
  accountMsal: {
    initialize: vi.fn(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'competitor-token' })
    ),
    loginPopup: vi.fn(() => Promise.resolve({})),
    logoutPopup: vi.fn(() => Promise.resolve()),
    clearCache: vi.fn(() => Promise.resolve()),
  },
}))

vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: accountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))

const { signUp, problems } = uiContent.registrations
const { competitorStep, form } = uiContent.account
const assign = vi.fn<(url: string) => void>()

function bjjeire(
  overrides: Partial<BjjEireCompetitionDto> = {}
): BjjEireCompetitionDto {
  return createBjjEireCompetition({
    id: 'bjjeire-competition-bjjeire',
    slug: 'bjjeire',
    name: 'BjjEire',
    entryFeeCents: 2500,
    registrationState: 'OPEN',
    ...overrides,
  })
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
  vi.stubGlobal('location', { href: window.location.href, assign })
})

afterEach(() => {
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('SignUpPage', () => {
  // #5013: signing in happens over this page, so the visitor returns to the sign-up afterwards.
  it('given a visitor who is not signed in, when they open the sign-up, then they are asked to sign in on the same page and see the divisions once they have', async () => {
    accountMsal.getAllAccounts.mockReturnValue([])
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    const eligible = seedEligibleDivisions(bjjEireCompetition.id, [
      createDivision({ weightClass: '-76 kg' }),
    ])
    const { user } = renderSignUpPage('bjjeire')

    expect(
      await screen.findByTestId(AccountSignInTestIds.ROOT)
    ).toBeInTheDocument()
    expect(eligible.calls).toHaveLength(0)

    accountMsal.loginPopup.mockImplementation(() => {
      accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
      return Promise.resolve({})
    })
    await user.click(screen.getByTestId(AccountSignInTestIds.BUTTON))

    expect(
      await screen.findAllByTestId(SignUpPageTestIds.DIVISION_OPTION)
    ).toHaveLength(1)
    expect(eligible.authorization).toEqual(['Bearer competitor-token'])
  })

  // #5014
  it('given a competitor with a complete profile, when the sign-up opens, then only the divisions the API calls eligible are offered, with the fee', async () => {
    const bjjEireCompetition = bjjeire({
      divisions: [
        createDivision({ weightClass: '-70 kg' }),
        createDivision({ weightClass: '-76 kg' }),
        createDivision({ weightClass: '-82 kg', belt: 'BLUE' }),
      ],
    })
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, [
      bjjEireCompetition.divisions[0],
      bjjEireCompetition.divisions[1],
    ])
    renderSignUpPage('bjjeire')

    const options = await screen.findAllByTestId(
      SignUpPageTestIds.DIVISION_OPTION
    )
    expect(options).toHaveLength(2)
    expect(options[0]).toHaveTextContent('-70 kg')
    expect(options[1]).toHaveTextContent('-76 kg')
    expect(screen.queryByText(/-82 kg/)).not.toBeInTheDocument()
    expect(screen.getByTestId(SignUpPageTestIds.FEE)).toHaveTextContent(
      '€25.00'
    )
  })

  // #5015, FR-012: both consents before paying; the fee never comes from the browser.
  it('given a chosen division, when both consents are ticked and the competitor continues, then the sign-up starts and they leave for Stripe Checkout', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    const division = bjjEireCompetition.divisions[0]
    seedEligibleDivisions(bjjEireCompetition.id, [division])
    const created = seedCreateRegistration(
      createRegistrationCheckout({
        checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_42',
      })
    )
    const { user } = renderSignUpPage('bjjeire')

    await user.click(
      await screen.findByRole('radio', {
        name: new RegExp(division.weightClass),
      })
    )
    await user.click(screen.getByTestId(SignUpPageTestIds.SUBMIT))
    expect(
      await screen.findByTestId(SignUpPageTestIds.FORM_ERROR)
    ).toHaveTextContent(signUp.consentsRequired)
    expect(created.calls).toHaveLength(0)

    await user.click(
      screen.getByRole('checkbox', { name: signUp.acceptPublicListing })
    )
    await user.click(screen.getByRole('checkbox', { name: signUp.acceptTerms }))
    await user.click(screen.getByTestId(SignUpPageTestIds.SUBMIT))

    await waitFor(() =>
      expect(assign).toHaveBeenCalledWith(
        'https://checkout.stripe.com/c/pay/cs_test_42'
      )
    )
    expect(created.calls).toEqual([
      {
        competitionId: bjjEireCompetition.id,
        divisionId: division.id,
        acceptPublicListing: true,
        acceptTerms: true,
      },
    ])
    expect(created.authorization).toEqual(['Bearer competitor-token'])
  })

  it('given no division chosen, when the competitor continues, then they are asked to choose one', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, bjjEireCompetition.divisions)
    const created = seedCreateRegistration(createRegistrationCheckout())
    const { user } = renderSignUpPage('bjjeire')

    await screen.findAllByTestId(SignUpPageTestIds.DIVISION_OPTION)
    await user.click(screen.getByTestId(SignUpPageTestIds.SUBMIT))

    expect(
      await screen.findByTestId(SignUpPageTestIds.FORM_ERROR)
    ).toHaveTextContent(signUp.divisionRequired)
    expect(created.calls).toHaveLength(0)
  })

  // #5020, #5017, #5042
  it.each([
    'urn:bjjeire:competition-full',
    'urn:bjjeire:already-registered',
    'urn:bjjeire:too-many-unpaid',
  ] as const)(
    'given the API refuses with %s, when the competitor continues, then they are told why and stay on the page',
    async type => {
      const bjjEireCompetition = bjjeire()
      seedBjjEireCompetition(bjjEireCompetition)
      seedEligibleDivisions(bjjEireCompetition.id, bjjEireCompetition.divisions)
      seedCreateRegistration({ problem: type })
      const { user } = renderSignUpPage('bjjeire')

      await user.click(await screen.findByRole('radio'))
      await user.click(
        screen.getByRole('checkbox', { name: signUp.acceptPublicListing })
      )
      await user.click(
        screen.getByRole('checkbox', { name: signUp.acceptTerms })
      )
      await user.click(screen.getByTestId(SignUpPageTestIds.SUBMIT))

      expect(
        await screen.findByTestId(SignUpPageTestIds.FORM_ERROR)
      ).toHaveTextContent(problems[type])
      expect(assign).not.toHaveBeenCalled()
    }
  )

  // #5019
  it('given a competitor under 18 on the competition day, when the sign-up opens, then it explains they cannot enter and offers no division', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisionsProblem(bjjEireCompetition.id, 'urn:bjjeire:under-18')
    renderSignUpPage('bjjeire')

    expect(
      await screen.findByTestId(SignUpPageTestIds.UNDER_18)
    ).toHaveTextContent(signUp.underEighteen)
    expect(
      screen.queryByTestId(SignUpPageTestIds.SUBMIT)
    ).not.toBeInTheDocument()
  })

  // #7004: the competitor details are asked for in the sign-up itself, then the sign-up carries on.
  it('given an account without competitor details, when the sign-up opens, then it asks for them first and offers the divisions once they are saved', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    const eligible = seedEligibleDivisions(bjjEireCompetition.id, [
      createDivision({ weightClass: '-76 kg' }),
    ])
    seedEligibleDivisionsProblem(
      bjjEireCompetition.id,
      'urn:bjjeire:profile-incomplete',
      true
    )
    seedOwnProfile(createBasicAccount())
    const save = seedSaveProfile(command =>
      createAccount({
        firstName: command.firstName,
        lastName: command.lastName,
      })
    )
    const { user } = renderSignUpPage('bjjeire')

    const step = await screen.findByTestId(CompetitorDetailsStepTestIds.ROOT)
    expect(
      within(step).getByRole('heading', { name: competitorStep.heading })
    ).toBeInTheDocument()
    expect(await within(step).findByLabelText(form.firstName)).toHaveValue(
      'Aoife'
    )
    expect(
      screen.queryByTestId(SignUpPageTestIds.SUBMIT)
    ).not.toBeInTheDocument()
    await user.selectOptions(
      within(step).getByLabelText(form.nationality),
      'IE'
    )
    await user.type(within(step).getByLabelText(form.dateOfBirth), '1990-04-12')
    await user.selectOptions(within(step).getByLabelText(form.gender), 'MALE')
    await user.selectOptions(within(step).getByLabelText(form.belt), 'BLUE')
    await user.type(within(step).getByLabelText(form.academyName), 'Team X')
    await user.click(
      within(step).getByRole('button', { name: competitorStep.submit })
    )

    const options = await screen.findAllByTestId(
      SignUpPageTestIds.DIVISION_OPTION
    )
    expect(options).toHaveLength(1)
    expect(options[0]).toHaveTextContent('-76 kg')
    expect(
      screen.queryByTestId(CompetitorDetailsStepTestIds.ROOT)
    ).not.toBeInTheDocument()
    expect(save.calls).toEqual([
      expect.objectContaining({
        firstName: 'Aoife',
        lastName: 'Byrne',
        competitorDetails: expect.objectContaining({
          nationality: 'IE',
          dateOfBirth: '1990-04-12',
          gender: 'MALE',
          belt: 'BLUE',
          academy: { name: 'Team X' },
        }),
      }),
    ])
    expect(eligible.calls).toHaveLength(1)
  })

  it('given no division matches the competitor, when the sign-up opens, then it says so', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, [])
    renderSignUpPage('bjjeire')

    expect(
      await screen.findByTestId(SignUpPageTestIds.NO_DIVISIONS)
    ).toHaveTextContent(signUp.noDivisions)
  })

  // #5003
  it('given registration is not open, when the sign-up page opens, then no division is offered', async () => {
    const bjjEireCompetition = bjjeire({ registrationState: 'CLOSED' })
    seedBjjEireCompetition(bjjEireCompetition)
    const eligible = seedEligibleDivisions(
      bjjEireCompetition.id,
      bjjEireCompetition.divisions
    )
    renderSignUpPage('bjjeire')

    expect(
      await screen.findByTestId(SignUpPageTestIds.NOT_OPEN)
    ).toHaveTextContent(signUp.notOpen)
    expect(eligible.calls).toHaveLength(0)
  })

  // #5016
  it('given the competitor came back from Checkout without paying, when the page opens, then it says nothing was charged and lets them return to the same payment', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, bjjEireCompetition.divisions)
    const resumed = seedResumeCheckout(
      'registration-9',
      createRegistrationCheckout({
        registrationId: 'registration-9',
        checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_9',
      })
    )
    const { user } = renderSignUpPage('bjjeire', 'registration-9')

    expect(
      await screen.findByTestId(SignUpPageTestIds.ABANDONED)
    ).toHaveTextContent(signUp.abandoned)
    await user.click(screen.getByTestId(SignUpPageTestIds.RESUME))

    await waitFor(() =>
      expect(assign).toHaveBeenCalledWith(
        'https://checkout.stripe.com/c/pay/cs_test_9'
      )
    )
    expect(resumed.calls).toHaveLength(1)
  })

  // #5016
  it('given the held place has lapsed, when the competitor tries to return to payment, then they are told to start again', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, bjjEireCompetition.divisions)
    seedResumeCheckout('registration-9', {
      problem: 'urn:bjjeire:hold-expired',
    })
    const { user } = renderSignUpPage('bjjeire', 'registration-9')

    await user.click(await screen.findByTestId(SignUpPageTestIds.RESUME))

    expect(
      await screen.findByTestId(SignUpPageTestIds.ABANDONED)
    ).toHaveTextContent(problems['urn:bjjeire:hold-expired'])
    expect(assign).not.toHaveBeenCalled()
  })

  it('given the API answers with an address that is not Stripe Checkout, when the sign-up starts, then the competitor is not sent there', async () => {
    const bjjEireCompetition = bjjeire()
    seedBjjEireCompetition(bjjEireCompetition)
    seedEligibleDivisions(bjjEireCompetition.id, bjjEireCompetition.divisions)
    seedCreateRegistration(
      createRegistrationCheckout({ checkoutUrl: 'https://evil.test/pay' })
    )
    const { user } = renderSignUpPage('bjjeire')

    await user.click(await screen.findByRole('radio'))
    await user.click(
      screen.getByRole('checkbox', { name: signUp.acceptPublicListing })
    )
    await user.click(screen.getByRole('checkbox', { name: signUp.acceptTerms }))
    await user.click(screen.getByTestId(SignUpPageTestIds.SUBMIT))

    expect(
      await screen.findByTestId(SignUpPageTestIds.FORM_ERROR)
    ).toHaveTextContent(problems.fallback)
    expect(assign).not.toHaveBeenCalled()
  })

  // #5020
  it('given the competition is full, when the sign-up page opens, then the competitor is told it is full and offered no division', async () => {
    const bjjEireCompetition = bjjeire({ registrationState: 'FULL' })
    seedBjjEireCompetition(bjjEireCompetition)
    const eligible = seedEligibleDivisions(
      bjjEireCompetition.id,
      bjjEireCompetition.divisions
    )
    renderSignUpPage('bjjeire')

    expect(
      await screen.findByTestId(SignUpPageTestIds.NOT_OPEN)
    ).toHaveTextContent(problems['urn:bjjeire:competition-full'])
    expect(eligible.calls).toHaveLength(0)
  })
})
