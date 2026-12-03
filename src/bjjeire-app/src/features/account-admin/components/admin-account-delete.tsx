import { useEffect, useRef, useState, type JSX } from 'react'
import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { AccountAdminTestIds } from '@/constants/accountDataTestIds'
import { deleteAccount } from '../api/account-admin-api'

const copy = uiContent.accountAdmin.delete

function isDeletionBlocked(error: unknown): boolean {
  if (!isAxiosError(error)) {
    return false
  }
  const type: unknown = (error.response?.data as { type?: unknown } | undefined)
    ?.type
  return type === 'urn:bjjeire:account-deletion-blocked'
}

interface AdminAccountDeleteProps {
  accountId: string
  onDeleted: () => void
}

/**
 * Deletes the account after a confirmation that says what self-service
 * deletion says (#7031). An open sign-up refuses it (#7027).
 */
export const AdminAccountDelete = function AdminAccountDelete({
  accountId,
  onDeleted,
}: AdminAccountDeleteProps): JSX.Element {
  const [confirming, setConfirming] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const dialog = useRef<HTMLDivElement>(null)
  const deleteButton = useRef<HTMLButtonElement>(null)
  const opened = useRef(false)
  // Focus moves into the confirmation as it opens, and back to "Delete account" as it closes, so a keyboard user is
  // never left at the top of the page.
  useEffect(() => {
    if (confirming) {
      opened.current = true
      dialog.current?.focus()
    } else if (opened.current) {
      deleteButton.current?.focus()
    }
  }, [confirming])
  const remove = useMutation({
    mutationFn: () => deleteAccount(accountId),
    onSuccess: () => onDeleted(),
    onError: failure =>
      setError(isDeletionBlocked(failure) ? copy.blocked : copy.failed),
  })

  return (
    <div className="space-y-3">
      {!confirming && (
        <Button
          ref={deleteButton}
          type="button"
          variant="outline"
          onClick={() => {
            setError(null)
            setConfirming(true)
          }}
          data-testid={AccountAdminTestIds.DELETE}
        >
          {copy.button}
        </Button>
      )}
      {confirming && (
        <div
          role="alertdialog"
          aria-labelledby="account-admin-delete-warning"
          tabIndex={-1}
          ref={dialog}
          className="space-y-3 rounded-lg p-4 ring-1 ring-danger-500 focus-visible:outline-2 focus-visible:outline-primary-500"
        >
          <p id="account-admin-delete-warning" className="text-sm text-fg">
            {copy.warning}
          </p>
          <ul className="list-disc space-y-1 pl-5 text-sm text-fg">
            <li>{copy.erased}</li>
            <li>{copy.ordersKept}</li>
            <li>{copy.ordersStillSent}</li>
          </ul>
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              disabled={remove.isPending}
              onClick={() => remove.mutate()}
              className="bg-danger-600 hover:bg-danger-700 dark:bg-danger-600 dark:hover:bg-danger-700"
              data-testid={AccountAdminTestIds.DELETE_CONFIRM}
            >
              {remove.isPending ? copy.deleting : copy.confirm}
            </Button>
            <Button
              type="button"
              variant="outline"
              disabled={remove.isPending}
              onClick={() => setConfirming(false)}
              data-testid={AccountAdminTestIds.DELETE_CANCEL}
            >
              {copy.cancel}
            </Button>
          </div>
        </div>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={AccountAdminTestIds.DELETE_ERROR}
        >
          {error}
        </p>
      )}
    </div>
  )
}
