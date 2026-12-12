import { useState, type JSX } from 'react'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button/button'
import LoadingState from '@/components/ui/state/loading-state'
import { FormField } from '@/components/ui/form/form-field'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import { currentStaff, registerPasskey } from '@/lib/staff-auth'
import { logger } from '@/lib/logger'
import { passkeysSupported } from '@/lib/webauthn'
import { useRedeemedLink } from '../hooks/useRedeemedLink'

const copy = uiContent.staff.link

const linkClass =
  'inline-block font-semibold text-primary-700 underline-offset-2 hover:underline dark:text-primary-300'

interface StaffLinkRedeemProps {
  /** The one-time token from the emailed link. */
  token: string
}

const AddPasskey = function AddPasskey(): JSX.Element {
  const [label, setLabel] = useState<string>(copy.passkeyDefaultLabel)
  const [state, setState] = useState<'idle' | 'adding' | 'added' | 'failed'>(
    'idle'
  )

  async function handleAdd(): Promise<void> {
    setState('adding')
    try {
      await registerPasskey(label.trim() || copy.passkeyDefaultLabel)
      setState('added')
    } catch (error) {
      // Cancelling the browser's prompt lands here too: the sign-in still stands.
      logger.warn('Passkey registration did not complete', error)
      setState('failed')
    }
  }

  if (state === 'added') {
    return (
      <p role="status" data-testid={StaffTestIds.PASSKEY_ADDED}>
        {copy.passkeyAdded}
      </p>
    )
  }
  return (
    <div className="space-y-3 border-t border-hairline pt-4 text-left">
      <h2 className="text-base font-semibold text-fg">{copy.passkeyHeading}</h2>
      <p className="text-sm text-fg-subtle">{copy.passkeyIntro}</p>
      <FormField
        id="staff-passkey-label"
        label={copy.passkeyLabel}
        value={label}
        onChange={setLabel}
      />
      <Button
        onClick={() => void handleAdd()}
        disabled={state === 'adding'}
        data-testid={StaffTestIds.PASSKEY_ADD}
      >
        {state === 'adding' ? copy.addingPasskey : copy.addPasskey}
      </Button>
      {state === 'failed' && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={StaffTestIds.PASSKEY_FAILED}
        >
          {copy.passkeyFailed}
        </p>
      )}
    </div>
  )
}

/**
 * The page an emailed staff link opens (#9101, #9106): it signs in once. A
 * first sign-in, with no passkey yet, offers to add one on this device.
 * Support access never registers a passkey: an operator has no standing login.
 */
export const StaffLinkRedeem = function StaffLinkRedeem({
  token,
}: StaffLinkRedeemProps): JSX.Element {
  const redeemed = useRedeemedLink(token)
  if (redeemed.isPending) {
    return <LoadingState message={copy.redeeming} />
  }
  const signedIn = redeemed.data === true
  const staff = currentStaff()

  if (!signedIn || staff === null) {
    return (
      <section
        className="mx-auto max-w-lg space-y-3 rounded-xl bg-surface-solid p-6 text-center ring-1 ring-hairline"
        data-testid={StaffTestIds.LINK_INVALID}
      >
        <h1 className="text-lg font-bold text-fg">{copy.invalidHeading}</h1>
        <p className="text-sm text-fg-subtle">{copy.invalid}</p>
        <Link to={paths.staffSignIn.getHref()} className={linkClass}>
          {copy.signInAgain}
        </Link>
      </section>
    )
  }

  const offerPasskey =
    !staff.support && staff.passkeys.length === 0 && passkeysSupported()
  return (
    <section
      className="mx-auto max-w-lg space-y-4 rounded-xl bg-surface-solid p-6 text-center ring-1 ring-hairline"
      data-testid={StaffTestIds.LINK_SIGNED_IN}
    >
      <h1 className="text-lg font-bold text-fg">{copy.signedInHeading}</h1>
      <p className="text-sm text-fg-subtle">
        {copy.welcome.replace('{name}', staff.displayName)}
      </p>
      {staff.support && staff.supportEndsAt && (
        <p className="text-sm text-fg-muted">
          {copy.supportNotice.replace(
            '{endsAt}',
            new Date(staff.supportEndsAt).toLocaleString()
          )}
        </p>
      )}
      {offerPasskey && <AddPasskey />}
      <Link
        to={paths.admin.getHref()}
        className={linkClass}
        data-testid={StaffTestIds.CONTINUE}
      >
        {copy.continue}
      </Link>
    </section>
  )
}
