import { useState, type SubmitEvent, type JSX } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { AccountAdminTestIds } from '@/constants/accountDataTestIds'
import { getAccountByEmail } from '../api/account-admin-api'
import { accountLookupKey } from '../api/query-keys'
import { AdminAccountDelete } from './admin-account-delete'
import { AdminAccountDetails } from './admin-account-details'

const copy = uiContent.accountAdmin

function isNotFound(error: unknown): boolean {
  return isAxiosError(error) && error.response?.status === 404
}

/**
 * Find an account by its whole email, view it, and delete it on request
 * (#7030, #7031). The email is sent as typed, trimmed and lower-cased: the
 * API finds nothing for part of one.
 */
export const AccountLookup = function AccountLookup(): JSX.Element {
  const queryClient = useQueryClient()
  const [typed, setTyped] = useState('')
  const [email, setEmail] = useState<string | null>(null)
  const [deleted, setDeleted] = useState(false)
  const lookup = useQuery({
    queryKey: accountLookupKey(email ?? ''),
    queryFn: () => getAccountByEmail(email ?? ''),
    enabled: email !== null,
    retry: false,
    // Personal data: held only while it is on screen.
    gcTime: 0,
  })

  function handleSubmit(event: SubmitEvent<HTMLFormElement>): void {
    event.preventDefault()
    const normalised = typed.trim().toLowerCase()
    setDeleted(false)
    // An empty search asks nothing and clears the last answer, so no stale message stays on screen.
    setEmail(normalised === '' ? null : normalised)
  }

  function handleDeleted(): void {
    if (email !== null) {
      queryClient.removeQueries({ queryKey: accountLookupKey(email) })
    }
    setEmail(null)
    setDeleted(true)
  }

  const account = email === null ? undefined : lookup.data

  return (
    <div className="space-y-6">
      <form
        role="search"
        noValidate
        onSubmit={handleSubmit}
        className="flex flex-wrap items-end gap-3"
        data-testid={AccountAdminTestIds.SEARCH}
      >
        <FormField
          id="account-admin-email"
          type="email"
          label={copy.search.label}
          value={typed}
          onChange={setTyped}
          className="min-w-64 flex-1"
        />
        <Button
          type="submit"
          disabled={lookup.isFetching}
          data-testid={AccountAdminTestIds.SEARCH_SUBMIT}
        >
          {lookup.isFetching ? copy.search.searching : copy.search.submit}
        </Button>
      </form>

      {deleted && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={AccountAdminTestIds.DELETED}
        >
          {copy.delete.deleted}
        </p>
      )}
      {email !== null && lookup.isLoading && <LoadingState />}
      {email !== null && lookup.isError && (
        <p
          role={isNotFound(lookup.error) ? 'status' : 'alert'}
          className="text-sm text-fg"
          data-testid={
            isNotFound(lookup.error)
              ? AccountAdminTestIds.NOT_FOUND
              : AccountAdminTestIds.ERROR
          }
        >
          {isNotFound(lookup.error) ? copy.search.notFound : copy.search.failed}
        </p>
      )}
      {account && (
        <div
          className="space-y-6 rounded-lg p-4 ring-1 ring-hairline"
          data-testid={AccountAdminTestIds.ACCOUNT}
        >
          <AdminAccountDetails account={account} />
          {account.id && (
            <AdminAccountDelete
              accountId={account.id}
              onDeleted={handleDeleted}
            />
          )}
        </div>
      )}
    </div>
  )
}
