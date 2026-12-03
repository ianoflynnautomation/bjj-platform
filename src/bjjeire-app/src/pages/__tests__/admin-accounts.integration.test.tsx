import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { AccountAdminTestIds } from '@/constants/accountDataTestIds'
import {
  renderAdminAccountsPage,
  seedAccountDelete,
  seedAccountLookup,
} from '@/features/account-admin/testing/account-admin-test-helpers'
import {
  createAdminAccount,
  createAdminAccountOrder,
  createAdminAccountSignUp,
  createCompetitorDetails,
} from '@/testing/factories/account.factory'

const { mockMsal } = vi.hoisted(() => ({
  mockMsal: {
    initialize: vi.fn<() => Promise<void>>(() => Promise.resolve()),
    getAllAccounts: vi.fn<() => object[]>(() => []),
    acquireTokenSilent: vi.fn(() =>
      Promise.resolve({ accessToken: 'organiser-token' })
    ),
    loginPopup: vi.fn<() => Promise<object>>(),
    ssoSilent: vi.fn<() => Promise<object>>(() =>
      Promise.reject(new Error('no session'))
    ),
    logoutPopup: vi.fn<() => Promise<void>>(),
  },
}))

vi.mock('@/lib/msal-config', () => ({
  msalInstance: mockMsal,
  loginRequest: { scopes: ['access_as_writer'] },
}))

const copy = uiContent.accountAdmin

function signedIn(): void {
  mockMsal.getAllAccounts.mockReturnValue([{ username: 'owner@bjjeire.test' }])
}

async function search(
  user: ReturnType<typeof renderAdminAccountsPage>['user'],
  email: string
): Promise<void> {
  const input = await screen.findByLabelText(copy.search.label)
  await user.clear(input)
  await user.type(input, email)
  await user.click(screen.getByRole('button', { name: copy.search.submit }))
}

beforeEach(() => {
  mockMsal.getAllAccounts.mockReturnValue([])
})

afterEach(() => {
  vi.restoreAllMocks()
  vi.clearAllMocks()
})

describe('AdminAccountsPage', () => {
  // #7032: the organiser's sign-in comes first; nothing is looked up without it.
  it('given nobody is signed in, when the accounts page opens, then it asks for the organiser sign-in and offers no search', async () => {
    const lookup = seedAccountLookup(createAdminAccount())
    renderAdminAccountsPage()

    expect(
      await screen.findByRole('heading', {
        name: uiContent.bjjEireCompetitionAdmin.signIn.heading,
      })
    ).toBeInTheDocument()
    expect(screen.queryByLabelText(copy.search.label)).not.toBeInTheDocument()
    expect(lookup.calls).toHaveLength(0)
  })

  // #7030
  it('given the organiser is signed in, when they search an exact email, then the account shows with its details, competitor details, sign-ups and orders, using the organiser token', async () => {
    signedIn()
    const account = createAdminAccount({
      signUps: [
        createAdminAccountSignUp({
          competitionName: 'Summer Open',
          status: 'AWAITING_PAYMENT',
        }),
      ],
      orders: [
        createAdminAccountOrder({
          number: 'BJE-20260530-0001',
          status: 'CONFIRMED',
        }),
      ],
    })
    const lookup = seedAccountLookup(account)
    const { user } = renderAdminAccountsPage()

    await search(user, '  Aoife@Example.test ')

    const shown = await screen.findByTestId(AccountAdminTestIds.ACCOUNT)
    expect(lookup.calls).toEqual(['aoife@example.test'])
    expect(lookup.authorization[0]).toBe('Bearer organiser-token')
    expect(within(shown).getByText('aoife@example.test')).toBeInTheDocument()
    expect(within(shown).getByText('Aoife Byrne')).toBeInTheDocument()
    expect(
      within(shown).getByRole('heading', { name: copy.competitor.heading })
    ).toBeInTheDocument()
    const signUp = within(shown).getByTestId(AccountAdminTestIds.SIGN_UP_ROW)
    expect(within(signUp).getByText('Summer Open')).toBeInTheDocument()
    expect(
      within(signUp).getByText(copy.signUps.status.AWAITING_PAYMENT)
    ).toBeInTheDocument()
    const order = within(shown).getByTestId(AccountAdminTestIds.ORDER_ROW)
    expect(within(order).getByText('BJE-20260530-0001')).toBeInTheDocument()
    expect(
      within(order).getByText(copy.orders.status.CONFIRMED)
    ).toBeInTheDocument()
  })

  // #7030
  it('given no account has the email, when the organiser searches part of one, then it says none was found and lists nothing', async () => {
    signedIn()
    seedAccountLookup(createAdminAccount())
    const { user } = renderAdminAccountsPage()

    await search(user, 'aoife')

    expect(
      await screen.findByTestId(AccountAdminTestIds.NOT_FOUND)
    ).toHaveTextContent(copy.search.notFound)
    expect(
      screen.queryByTestId(AccountAdminTestIds.ACCOUNT)
    ).not.toBeInTheDocument()
  })

  // #7030: a field the holder never gave says so, rather than showing a label with nothing under it.
  it('given an account without a phone or address, when it is shown, then those rows say they were not given', async () => {
    signedIn()
    seedAccountLookup(
      createAdminAccount({
        competitorDetails: createCompetitorDetails({
          phone: null,
          address: null,
        }),
      })
    )
    const { user } = renderAdminAccountsPage()

    await search(user, 'aoife@example.test')

    const shown = await screen.findByTestId(AccountAdminTestIds.ACCOUNT)
    for (const label of [copy.competitor.phone, copy.competitor.address]) {
      const row = within(shown).getByText(label).parentElement
      expect(row).toHaveTextContent(`${label}${copy.competitor.notGiven}`)
    }
  })

  // #7030: an empty search clears the last answer instead of leaving it on screen.
  it('given a not-found answer is shown, when the organiser searches with an empty box, then the answer is cleared and nothing is requested', async () => {
    signedIn()
    const lookup = seedAccountLookup(createAdminAccount())
    const { user } = renderAdminAccountsPage()
    await search(user, 'aoife')
    await screen.findByTestId(AccountAdminTestIds.NOT_FOUND)

    await user.clear(screen.getByLabelText(copy.search.label))
    await user.click(screen.getByRole('button', { name: copy.search.submit }))

    expect(
      screen.queryByTestId(AccountAdminTestIds.NOT_FOUND)
    ).not.toBeInTheDocument()
    expect(lookup.calls).toEqual(['aoife'])
  })

  // #7032: the organiser can look and delete, but nothing on the page edits the account.
  it('given an account is shown, when the organiser looks for a way to change it, then there is no form field or save control for its details', async () => {
    signedIn()
    seedAccountLookup(createAdminAccount())
    const { user } = renderAdminAccountsPage()

    await search(user, 'aoife@example.test')

    const shown = await screen.findByTestId(AccountAdminTestIds.ACCOUNT)
    expect(within(shown).queryAllByRole('textbox')).toHaveLength(0)
    expect(within(shown).queryAllByRole('combobox')).toHaveLength(0)
    expect(
      within(shown)
        .getAllByRole('button')
        .map(b => b.textContent)
    ).toEqual([copy.delete.button])
    expect(within(shown).getByText(copy.details.readOnly)).toBeInTheDocument()
  })

  // #7031
  it('given an account is shown, when the organiser deletes it and confirms, then the deletion is sent for that account and the page says it is gone', async () => {
    signedIn()
    const account = createAdminAccount()
    seedAccountLookup(account)
    const remove = seedAccountDelete()
    const { user } = renderAdminAccountsPage()
    await search(user, 'aoife@example.test')
    await screen.findByTestId(AccountAdminTestIds.ACCOUNT)

    await user.click(screen.getByRole('button', { name: copy.delete.button }))
    const dialog = screen.getByRole('alertdialog')
    // Focus moves into the confirmation as it opens, so a keyboard user lands on it.
    expect(dialog).toHaveFocus()
    expect(within(dialog).getByText(copy.delete.erased)).toBeInTheDocument()
    expect(within(dialog).getByText(copy.delete.ordersKept)).toBeInTheDocument()
    expect(remove.calls).toHaveLength(0)
    await user.click(
      within(dialog).getByRole('button', { name: copy.delete.confirm })
    )

    expect(
      await screen.findByTestId(AccountAdminTestIds.DELETED)
    ).toHaveTextContent(copy.delete.deleted)
    expect(remove.calls).toEqual([account.id])
    expect(remove.authorization[0]).toBe('Bearer organiser-token')
    expect(
      screen.queryByTestId(AccountAdminTestIds.ACCOUNT)
    ).not.toBeInTheDocument()
  })

  // #7031
  it('given an account with an open sign-up, when the organiser confirms the deletion, then it says to cancel the sign-up first and keeps the account shown', async () => {
    signedIn()
    seedAccountLookup(createAdminAccount())
    seedAccountDelete(409)
    const { user } = renderAdminAccountsPage()
    await search(user, 'aoife@example.test')
    await screen.findByTestId(AccountAdminTestIds.ACCOUNT)

    await user.click(screen.getByRole('button', { name: copy.delete.button }))
    await user.click(screen.getByRole('button', { name: copy.delete.confirm }))

    expect(
      await screen.findByTestId(AccountAdminTestIds.DELETE_ERROR)
    ).toHaveTextContent(copy.delete.blocked)
    expect(screen.getByTestId(AccountAdminTestIds.ACCOUNT)).toBeInTheDocument()
  })

  // #7031
  it('given the delete dialog is open, when the organiser keeps the account, then nothing is deleted and focus returns to Delete account', async () => {
    signedIn()
    seedAccountLookup(createAdminAccount())
    const remove = seedAccountDelete()
    const { user } = renderAdminAccountsPage()
    await search(user, 'aoife@example.test')
    await screen.findByTestId(AccountAdminTestIds.ACCOUNT)

    await user.click(screen.getByRole('button', { name: copy.delete.button }))
    await user.click(screen.getByRole('button', { name: copy.delete.cancel }))

    await waitFor(() =>
      expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    )
    expect(remove.calls).toHaveLength(0)
    expect(
      screen.getByRole('button', { name: copy.delete.button })
    ).toHaveFocus()
  })
})
