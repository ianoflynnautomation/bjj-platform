import { useState, type JSX, type SyntheticEvent } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { CompetitionAdminTestIds } from '@/constants/competitionDataTestIds'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import {
  requestSignInLink,
  signInAdmin,
  signInLocally,
  usesLocalSignIn,
} from '@/lib/staff-auth'
import { logger } from '@/lib/logger'
import { passkeysSupported } from '@/lib/webauthn'

const copy = uiContent.staff.signIn

interface StaffSignInPanelProps {
  /** What the staff member signs in to do. */
  message?: string
  /** Called once a sign-in has verified. */
  onSignedIn?: () => void
  /** Shown above the sign-in, such as a sign-out that did not finish. */
  notice?: string | null
}

/**
 * Staff sign-in (spec 007 FR-003, #9101): a passkey on this device, or an
 * emailed link that works once. Under local development (ADR-0014) the API's
 * local sign-in takes a staff email instead, with no passkey.
 */
export const StaffSignInPanel = function StaffSignInPanel({
  message = copy.message,
  onSignedIn,
  notice = null,
}: StaffSignInPanelProps): JSX.Element {
  const local = usesLocalSignIn()
  const [email, setEmail] = useState('')
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const [linkState, setLinkState] = useState<
    'idle' | 'sending' | 'sent' | 'failed'
  >('idle')
  const canUsePasskeys = local || passkeysSupported()

  async function handleSignIn(): Promise<void> {
    setFailed(false)
    setBusy(true)
    try {
      const signedIn = local ? await signInLocally(email) : await signInAdmin()
      setBusy(false)
      if (signedIn) {
        onSignedIn?.()
      } else {
        setFailed(true)
      }
    } catch (error) {
      // Cancelling the browser's passkey prompt lands here too.
      logger.warn('Staff sign-in did not complete', error)
      setBusy(false)
      setFailed(true)
    }
  }

  async function handleLink(
    event: SyntheticEvent<HTMLFormElement>
  ): Promise<void> {
    event.preventDefault()
    if (email.trim() === '') {
      return
    }
    setLinkState('sending')
    try {
      await requestSignInLink(email)
      setLinkState('sent')
    } catch (error) {
      logger.warn('Sign-in link request failed', error)
      setLinkState('failed')
    }
  }

  return (
    <section
      aria-labelledby="admin-sign-in-heading"
      className="mx-auto my-10 max-w-lg rounded-xl bg-surface-solid p-6 text-center shadow-card ring-1 ring-hairline"
      data-testid={CompetitionAdminTestIds.SIGN_IN}
    >
      <h1 id="admin-sign-in-heading" className="text-lg font-bold text-fg">
        {copy.heading}
      </h1>
      <p className="mt-1 text-sm text-fg-subtle">
        {local ? copy.localMessage : message}
      </p>
      {notice !== null && (
        <p
          role="alert"
          className="mt-3 text-sm text-danger-600 dark:text-danger-400"
        >
          {notice}
        </p>
      )}
      {failed && (
        <p
          role="alert"
          className="mt-3 text-sm text-danger-600 dark:text-danger-400"
        >
          {copy.failed}
        </p>
      )}
      {local && (
        <FormField
          id="staff-sign-in-local-email"
          label={copy.email}
          type="email"
          value={email}
          onChange={setEmail}
          className="mt-4 text-left"
        />
      )}
      {canUsePasskeys ? (
        <Button
          className="mt-6"
          onClick={() => void handleSignIn()}
          disabled={busy}
          data-testid={CompetitionAdminTestIds.SIGN_IN_BUTTON}
        >
          {busy && copy.signingIn}
          {!busy && (local ? copy.localButton : copy.passkey)}
        </Button>
      ) : (
        <p className="mt-4 text-sm text-fg-muted">{copy.noPasskeys}</p>
      )}
      {!local && (
        <form
          className="mt-8 space-y-3 border-t border-hairline pt-6 text-left"
          onSubmit={event => void handleLink(event)}
          data-testid={StaffTestIds.SIGN_IN_LINK_FORM}
        >
          <h2 className="text-base font-semibold text-fg">
            {copy.linkHeading}
          </h2>
          <p className="text-sm text-fg-subtle">{copy.linkIntro}</p>
          <FormField
            id="staff-sign-in-email"
            label={copy.email}
            type="email"
            value={email}
            onChange={value => {
              setEmail(value)
              setLinkState('idle')
            }}
          />
          <Button
            type="submit"
            variant="outline"
            disabled={linkState === 'sending'}
            data-testid={StaffTestIds.SIGN_IN_LINK_BUTTON}
          >
            {linkState === 'sending' ? copy.sendingLink : copy.sendLink}
          </Button>
          {linkState === 'sent' && (
            <p role="status" data-testid={StaffTestIds.SIGN_IN_LINK_SENT}>
              {copy.linkSent}
            </p>
          )}
          {linkState === 'failed' && (
            <p
              role="alert"
              className="text-sm text-danger-600 dark:text-danger-400"
            >
              {copy.linkFailed}
            </p>
          )}
        </form>
      )}
    </section>
  )
}
