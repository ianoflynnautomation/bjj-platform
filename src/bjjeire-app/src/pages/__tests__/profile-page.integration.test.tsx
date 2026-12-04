import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { AccountProfileTestIds } from '@/constants/accountDataTestIds'
import {
  createAccount,
  createBasicAccount,
  createCompetitorDetails,
  createCompetitorHistory,
  createCompetitionMedals,
} from '@/testing/factories/account.factory'
import {
  renderProfilePage,
  seedAccountDataExport,
  seedDeleteAccount,
  seedAcademySuggestions,
  seedOwnHistory,
  seedOwnProfile,
  seedSaveProfile,
} from '@/features/account/testing/account-test-helpers'

interface MockMsal {
  initialize: ReturnType<typeof vi.fn<() => Promise<void>>>
  getAllAccounts: ReturnType<typeof vi.fn<() => object[]>>
  acquireTokenSilent: ReturnType<
    typeof vi.fn<() => Promise<{ accessToken: string }>>
  >
  loginPopup: ReturnType<typeof vi.fn<() => Promise<object>>>
  logoutPopup: ReturnType<typeof vi.fn<(request?: object) => Promise<void>>>
  clearCache: ReturnType<typeof vi.fn<(request?: object) => Promise<void>>>
}

const { accountMsal, adminMsal } = vi.hoisted(() => {
  const make = (token: string): MockMsal => ({
    initialize: vi.fn<() => Promise<void>>(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn<() => Promise<{ accessToken: string }>>(() =>
      Promise.resolve({ accessToken: token })
    ),
    loginPopup: vi.fn<() => Promise<object>>(() => Promise.resolve({})),
    logoutPopup: vi.fn<(request?: object) => Promise<void>>(() =>
      Promise.resolve()
    ),
    clearCache: vi.fn<(request?: object) => Promise<void>>(() =>
      Promise.resolve()
    ),
  })
  return {
    accountMsal: make('competitor-token'),
    adminMsal: make('organiser-token'),
  }
})

vi.mock('@/lib/account-msal-config', () => ({
  accountMsalInstance: accountMsal,
  accountLoginRequest: { scopes: ['access_as_account'] },
}))
vi.mock('@/lib/msal-config', () => ({
  msalInstance: adminMsal,
  loginRequest: { scopes: ['access_as_writer'] },
}))

const { signIn, profile, form, history, account, validation } =
  uiContent.account

function signedIn(): void {
  accountMsal.getAllAccounts.mockReturnValue([{ username: 'aoife' }])
}

beforeEach(() => {
  accountMsal.getAllAccounts.mockReturnValue([])
  seedOwnHistory(createCompetitorHistory())
})

afterEach(() => {
  vi.clearAllMocks()
})

describe('ProfilePage', () => {
  // #5006, #5013: signing in or registering happens on this page, and the visitor stays where they asked to go.
  it('given a visitor who is not signed in, when the page opens, then it offers sign-in or registration and loads no profile', async () => {
    const own = seedOwnProfile(createAccount())
    renderProfilePage()

    expect(
      await screen.findByRole('heading', { name: signIn.heading })
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: signIn.button })
    ).toBeInTheDocument()
    expect(own.calls).toHaveLength(0)
  })

  it('given a visitor who is not signed in, when they sign in, then the competitor tenant is used and their profile loads on the same page', async () => {
    const own = seedOwnProfile(createAccount())
    const { user } = renderProfilePage()

    accountMsal.loginPopup.mockImplementation(() => {
      signedIn()
      return Promise.resolve({})
    })
    await user.click(await screen.findByRole('button', { name: signIn.button }))

    expect(
      await screen.findByRole('heading', { name: profile.heading })
    ).toBeInTheDocument()
    expect(accountMsal.loginPopup).toHaveBeenCalledTimes(1)
    expect(adminMsal.loginPopup).not.toHaveBeenCalled()
    expect(own.authorization).toEqual(['Bearer competitor-token'])
  })

  // #7003 (and #5007): creating an account asks for the names only.
  it('given a visitor with no account yet, when they fill in their names and save, then only the names are sent and the account is shown back as saved', async () => {
    signedIn()
    seedOwnProfile(null)
    const save = seedSaveProfile(command =>
      createBasicAccount({
        firstName: command.firstName,
        lastName: command.lastName,
      })
    )
    const { user } = renderProfilePage()

    expect(
      await screen.findByRole('heading', { name: profile.createHeading })
    ).toBeInTheDocument()
    // The API answers 200 with an unsaved account, never 404, and already knows the sign-in email.
    expect(screen.getByTestId(AccountProfileTestIds.EMAIL)).toHaveTextContent(
      'new@example.test'
    )
    expect(
      screen.queryByTestId(AccountProfileTestIds.INCOMPLETE)
    ).not.toBeInTheDocument()
    expect(screen.queryByLabelText(form.nationality)).not.toBeInTheDocument()
    expect(screen.queryByLabelText(form.dateOfBirth)).not.toBeInTheDocument()
    expect(screen.queryByLabelText(form.belt)).not.toBeInTheDocument()
    await user.type(screen.getByLabelText(form.firstName), 'Aoife')
    await user.type(screen.getByLabelText(form.lastName), 'Byrne')
    await user.click(screen.getByRole('button', { name: profile.submit }))

    expect(
      await screen.findByTestId(AccountProfileTestIds.FORM_NOTICE)
    ).toHaveTextContent(profile.saved)
    expect(save.calls).toEqual([{ firstName: 'Aoife', lastName: 'Byrne' }])
    expect(save.authorization).toEqual(['Bearer competitor-token'])
    expect(screen.getByLabelText(form.firstName)).toHaveValue('Aoife')
    expect(
      screen.getByTestId(AccountProfileTestIds.COMPETITOR_DETAILS_LATER)
    ).toHaveTextContent(profile.competitorDetailsLater)
  })

  it('given an empty form, when the visitor saves, then the missing names are named and nothing is sent', async () => {
    signedIn()
    seedOwnProfile(null)
    const save = seedSaveProfile(() => createBasicAccount())
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: profile.submit })
    )

    expect(screen.getByText(validation.firstNameRequired)).toBeInTheDocument()
    expect(screen.getByText(validation.lastNameRequired)).toBeInTheDocument()
    expect(save.calls).toHaveLength(0)
  })

  it('given a competitor with competitor details, when they save without a belt, then the missing detail is named and nothing is sent', async () => {
    signedIn()
    seedOwnProfile(
      createAccount({
        competitorDetails: createCompetitorDetails({ belt: null }),
        profileComplete: false,
      })
    )
    const save = seedSaveProfile(() => createAccount())
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: profile.submit })
    )

    expect(screen.getByText(validation.beltRequired)).toBeInTheDocument()
    expect(save.calls).toHaveLength(0)
  })

  // #9013: the directory is retired; academies are typed, with names other competitors already used.
  it('given academy names other competitors used, when the competitor types two letters and picks a suggestion, then that name is sent as their academy', async () => {
    signedIn()
    seedOwnProfile(
      createAccount({
        competitorDetails: createCompetitorDetails({ academy: null }),
      })
    )
    const suggestions = seedAcademySuggestions([
      'Dublin Grappling',
      'Dún Laoghaire BJJ',
    ])
    const save = seedSaveProfile(() => createAccount())
    const { user } = renderProfilePage()

    await user.click(await screen.findByLabelText(form.academyTyped))
    await user.type(screen.getByLabelText(form.academyName), 'd')
    expect(
      screen.queryByTestId(AccountProfileTestIds.ACADEMY_SUGGESTIONS)
    ).not.toBeInTheDocument()
    await user.type(screen.getByLabelText(form.academyName), 'u')

    const options = await screen.findAllByTestId(
      AccountProfileTestIds.ACADEMY_OPTION
    )
    expect(options.map(option => option.textContent)).toEqual([
      'Dublin Grappling',
      'Dún Laoghaire BJJ',
    ])
    expect(suggestions.queries).toContain('du')
    await user.click(options[0])
    expect(screen.getByLabelText(form.academyName)).toHaveValue(
      'Dublin Grappling'
    )
    await user.click(screen.getByRole('button', { name: profile.submit }))

    await waitFor(() => expect(save.calls).toHaveLength(1))
    expect(save.calls[0].competitorDetails?.academy).toEqual({
      name: 'Dublin Grappling',
    })
  })

  // #9013: a suggestion is only an offer; the competitor's own text is kept.
  it('given suggestions are offered, when the competitor keeps typing their own name, then their text is sent as their academy', async () => {
    signedIn()
    seedOwnProfile(
      createAccount({
        competitorDetails: createCompetitorDetails({ academy: null }),
      })
    )
    seedAcademySuggestions(['Dublin Grappling'])
    const save = seedSaveProfile(() => createAccount())
    const { user } = renderProfilePage()

    await user.click(await screen.findByLabelText(form.academyTyped))
    await user.type(screen.getByLabelText(form.academyName), 'Dublin Garage')
    await user.click(screen.getByRole('button', { name: profile.submit }))

    await waitFor(() => expect(save.calls).toHaveLength(1))
    expect(save.calls[0].competitorDetails?.academy).toEqual({
      name: 'Dublin Garage',
    })
  })

  // #9013: no hidden copy of the gym directory, and no gym choice left to make.
  it('given the academy field, when it opens, then it offers no gym directory choice', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    renderProfilePage()

    expect(await screen.findByLabelText(form.academyTyped)).toBeInTheDocument()
    expect(screen.getByLabelText(form.academyNone)).toBeInTheDocument()
    expect(screen.queryAllByRole('radio', { name: /directory/i })).toHaveLength(
      0
    )
  })

  // #9013
  it('given a saved academy, when the competitor chooses no academy and clears the affiliation, then neither is sent', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    const save = seedSaveProfile(() => createAccount())
    const { user } = renderProfilePage()

    await user.click(await screen.findByLabelText(form.academyNone))
    await user.clear(screen.getByLabelText(form.affiliation))
    await user.click(screen.getByRole('button', { name: profile.submit }))

    await waitFor(() => expect(save.calls).toHaveLength(1))
    expect(save.calls[0].competitorDetails).toMatchObject({
      academy: null,
      affiliation: null,
    })
  })

  it('given a profile without nationality, gender or belt, when it opens, then the competitor is told it is not complete enough to sign up', async () => {
    signedIn()
    seedOwnProfile(
      createAccount({
        competitorDetails: createCompetitorDetails({
          nationality: null,
          belt: null,
        }),
        profileComplete: false,
      })
    )
    renderProfilePage()

    expect(
      await screen.findByTestId(AccountProfileTestIds.INCOMPLETE)
    ).toHaveTextContent(profile.incomplete)
  })

  // #5039
  it('given medals won, when the profile opens, then the totals and each competition with its medals are shown', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    seedOwnHistory(
      createCompetitorHistory({
        gold: 1,
        silver: 2,
        bronze: 0,
        competitions: [
          createCompetitionMedals({ name: 'BjjEire', gold: 1, silver: 1 }),
          createCompetitionMedals({
            competitionId: 'second',
            slug: 'bjjeire-spring',
            name: 'BjjEire Spring',
            gold: 0,
            silver: 1,
          }),
        ],
      })
    )
    renderProfilePage()

    expect(
      await screen.findByTestId(AccountProfileTestIds.HISTORY_GOLD)
    ).toHaveTextContent('1')
    expect(
      screen.getByTestId(AccountProfileTestIds.HISTORY_SILVER)
    ).toHaveTextContent('2')
    expect(
      screen.getByTestId(AccountProfileTestIds.HISTORY_BRONZE)
    ).toHaveTextContent('0')
    const rows = screen.getAllByTestId(AccountProfileTestIds.HISTORY_ROW)
    expect(rows).toHaveLength(2)
    expect(
      within(rows[1]).getByRole('link', { name: 'BjjEire Spring' })
    ).toHaveAttribute('href', '/competitions/bjjeire-spring')
    // #3011
    expect(
      screen.getByRole('columnheader', { name: 'Competitions entered' })
    ).toBeInTheDocument()
  })

  // #5039
  it('given no competitions entered, when the profile opens, then the medals section says so', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    renderProfilePage()

    expect(
      await screen.findByTestId(AccountProfileTestIds.HISTORY_EMPTY)
    ).toHaveTextContent(history.empty)
  })

  // #5012
  it('given a signed-in competitor, when they confirm account deletion, then the account is deleted and this site forgets them without a popup', async () => {
    signedIn()
    // The popup would open after an await, not from the click, so a browser may block it.
    accountMsal.clearCache.mockImplementation(() => {
      accountMsal.getAllAccounts.mockReturnValue([])
      return Promise.resolve()
    })
    seedOwnProfile(createAccount())
    const remove = seedDeleteAccount()
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: account.delete })
    )
    expect(remove.calls).toHaveLength(0)
    await user.click(
      screen.getByRole('button', { name: account.deleteConfirm })
    )

    await waitFor(() => expect(remove.calls).toHaveLength(1))
    expect(remove.authorization).toEqual(['Bearer competitor-token'])
    await waitFor(() =>
      expect(accountMsal.clearCache).toHaveBeenCalledWith({
        account: { username: 'aoife' },
      })
    )
    expect(accountMsal.logoutPopup).not.toHaveBeenCalled()
    expect(
      await screen.findByRole('heading', { name: signIn.heading })
    ).toBeInTheDocument()
  })

  // #7021
  it('given a signed-in account holder, when they choose to delete their account, then before confirming they are told what is erased, what is kept for six years and why, that kept orders never return, and that undispatched orders are still sent', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    const remove = seedDeleteAccount()
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: account.delete })
    )

    const dialog = screen.getByRole('alertdialog')
    expect(dialog).toHaveTextContent(account.deleteErased)
    expect(dialog).toHaveTextContent(account.deleteOrdersKept)
    expect(dialog).toHaveTextContent(account.deleteOrdersNeverReturn)
    expect(dialog).toHaveTextContent(account.deleteOrdersStillSent)
    expect(account.deleteOrdersKept).toMatch(/six years/)
    expect(remove.calls).toHaveLength(0)
  })

  // #5012, #7027
  it('given an active sign-up, when the competitor tries to delete their account, then they are told to cancel it first and stay signed in', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    seedDeleteAccount(409)
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: account.delete })
    )
    await user.click(
      screen.getByRole('button', { name: account.deleteConfirm })
    )

    expect(
      await screen.findByTestId(AccountProfileTestIds.DELETE_ERROR)
    ).toHaveTextContent(account.hasActiveRegistration)
    expect(accountMsal.logoutPopup).not.toHaveBeenCalled()
  })

  // #7028
  it('given a signed-in account holder, when they choose "Download my data", then the export is fetched with their token and saved as bjjeire-account-data.json unchanged', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    const file = '{"account":{"email":"aoife@example.test"},"orders":[]}'
    const exported = seedAccountDataExport(file)
    const blobs: Blob[] = []
    const createObjectURL = vi
      .spyOn(URL, 'createObjectURL')
      .mockImplementation((blob: Blob | MediaSource) => {
        if (blob instanceof Blob) {
          blobs.push(blob)
        }
        return 'blob:account-data'
      })
    const revokeObjectURL = vi
      .spyOn(URL, 'revokeObjectURL')
      .mockImplementation(() => undefined)
    const fileNames: string[] = []
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(function record(this: HTMLAnchorElement) {
        fileNames.push(this.download)
      })
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: account.exportData })
    )

    await waitFor(() => expect(click).toHaveBeenCalledTimes(1))
    expect(exported.authorization).toEqual(['Bearer competitor-token'])
    // The file name matches the API's Content-Disposition.
    expect(fileNames).toEqual(['bjjeire-account-data.json'])
    expect(blobs).toHaveLength(1)
    expect(blobs[0]?.type).toBe('application/json')
    expect(await blobs[0]?.text()).toBe(file)
    expect(
      screen.queryByTestId(AccountProfileTestIds.EXPORT_ERROR)
    ).not.toBeInTheDocument()
    expect(createObjectURL).toHaveBeenCalledTimes(1)
    click.mockRestore()
    createObjectURL.mockRestore()
    revokeObjectURL.mockRestore()
  })

  // #7028
  it('given too many downloads in the last hour, when the account holder asks again, then they are told to try later and no file is saved', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    seedAccountDataExport(429)
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined)
    const { user } = renderProfilePage()

    await user.click(
      await screen.findByRole('button', { name: account.exportData })
    )

    expect(
      await screen.findByTestId(AccountProfileTestIds.EXPORT_ERROR)
    ).toHaveTextContent(account.exportTooMany)
    expect(click).not.toHaveBeenCalled()
    click.mockRestore()
  })

  it('given a signed-in competitor, when they sign out, then the sign-in is offered again', async () => {
    signedIn()
    seedOwnProfile(createAccount())
    const { user } = renderProfilePage()

    accountMsal.logoutPopup.mockImplementation(() => {
      accountMsal.getAllAccounts.mockReturnValue([])
      return Promise.resolve()
    })
    await user.click(
      await screen.findByRole('button', { name: account.signOut })
    )

    expect(
      await screen.findByRole('heading', { name: signIn.heading })
    ).toBeInTheDocument()
  })
})
