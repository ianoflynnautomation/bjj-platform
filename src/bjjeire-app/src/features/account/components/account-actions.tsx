import { useState, type JSX } from 'react'
import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { AccountProfileTestIds } from '@/constants/accountDataTestIds'
import {
  ACCOUNT_DATA_FILE_NAME,
  deleteOwnAccount,
  exportOwnData,
} from '../api/account-api'
import {
  accountProblemMessage,
  isActiveRegistrationConflict,
} from '../utils/problem-message'
import { useAccountSession } from '../hooks/useAccountSession'
import { saveFile } from '../utils/save-file'

const { account } = uiContent.account

/** The export answers in text, so its problem document is not parsed: the status decides. */
function exportProblemMessage(failure: unknown): string {
  if (isAxiosError(failure) && failure.response?.status === 429) {
    return account.exportTooMany
  }
  if (isAxiosError(failure) && failure.response?.status === 401) {
    return accountProblemMessage(failure)
  }
  return account.exportFailed
}

/** Sign out, download the account's data (#7028), and delete the account after a confirmation (#5012). */
export const AccountActions = function AccountActions(): JSX.Element {
  const { signOut, forget } = useAccountSession()
  const [confirming, setConfirming] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [exportError, setExportError] = useState<string | null>(null)
  const download = useMutation({
    mutationFn: exportOwnData,
    onMutate: () => setExportError(null),
    onSuccess: text =>
      saveFile(text, ACCOUNT_DATA_FILE_NAME, 'application/json'),
    onError: failure => setExportError(exportProblemMessage(failure)),
  })
  const remove = useMutation({
    mutationFn: deleteOwnAccount,
    onSuccess: () => forget(),
    onError: failure =>
      setError(
        isActiveRegistrationConflict(failure)
          ? account.hasActiveRegistration
          : accountProblemMessage(failure)
      ),
  })

  return (
    <section aria-labelledby="competitor-account-heading" className="space-y-4">
      <h2 id="competitor-account-heading" className="text-lg font-bold text-fg">
        {account.heading}
      </h2>
      <div className="flex flex-wrap gap-3">
        <Button
          type="button"
          variant="outline"
          onClick={() => void signOut()}
          data-testid={AccountProfileTestIds.SIGN_OUT}
        >
          {account.signOut}
        </Button>
        <Button
          type="button"
          variant="outline"
          disabled={download.isPending}
          onClick={() => download.mutate()}
          data-testid={AccountProfileTestIds.EXPORT}
        >
          {download.isPending ? account.exporting : account.exportData}
        </Button>
        {!confirming && (
          <Button
            type="button"
            variant="outline"
            onClick={() => {
              setError(null)
              setConfirming(true)
            }}
            data-testid={AccountProfileTestIds.DELETE}
          >
            {account.delete}
          </Button>
        )}
      </div>
      {confirming && (
        <div
          role="alertdialog"
          aria-labelledby="competitor-delete-warning"
          className="space-y-3 rounded-lg p-4 ring-1 ring-danger-500"
        >
          <p id="competitor-delete-warning" className="text-sm text-fg">
            {account.deleteWarning}
          </p>
          {/* #7021: what is erased, what is kept and why, before the holder confirms. */}
          <ul className="list-disc space-y-1 pl-5 text-sm text-fg">
            <li>{account.deleteErased}</li>
            <li>{account.deleteOrdersKept}</li>
            <li>{account.deleteOrdersNeverReturn}</li>
            <li>{account.deleteOrdersStillSent}</li>
          </ul>
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              disabled={remove.isPending}
              onClick={() => remove.mutate()}
              className="bg-danger-600 hover:bg-danger-700 dark:bg-danger-600 dark:hover:bg-danger-700"
              data-testid={AccountProfileTestIds.DELETE_CONFIRM}
            >
              {remove.isPending ? account.deleting : account.deleteConfirm}
            </Button>
            <Button
              type="button"
              variant="outline"
              disabled={remove.isPending}
              onClick={() => setConfirming(false)}
              data-testid={AccountProfileTestIds.DELETE_CANCEL}
            >
              {account.deleteCancel}
            </Button>
          </div>
        </div>
      )}
      {exportError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={AccountProfileTestIds.EXPORT_ERROR}
        >
          {exportError}
        </p>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={AccountProfileTestIds.DELETE_ERROR}
        >
          {error}
        </p>
      )}
    </section>
  )
}
