import { isAxiosError } from 'axios'
import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import type { NotificationKinds } from '@/types/member-app'
import {
  pushPublicKey,
  subscriptionKeys,
  urlBase64ToBytes,
} from '../push-config'
import { registerPhone } from '../api/member-app-api'
import {
  useNotificationKinds,
  usePushSubscriptions,
  useSaveNotificationKinds,
} from '../hooks/use-member-app'

const copy = uiContent.memberApp.notifications

const KIND_KEYS = ['booking', 'waitlist', 'payment', 'promotion'] as const

function phoneCanPush(): boolean {
  return (
    typeof window !== 'undefined' &&
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window &&
    pushPublicKey() !== ''
  )
}

/** Per-kind switches. One off is stored for email and for every phone (#9272's screen). */
export const NotificationSettings =
  function NotificationSettings(): JSX.Element {
    const kinds = useNotificationKinds()
    const phones = usePushSubscriptions()
    const save = useSaveNotificationKinds()
    const emailOnly = !phoneCanPush()

    async function turnOn(): Promise<void> {
      if (!phoneCanPush()) {
        return
      }
      const permission = await Notification.requestPermission()
      if (permission !== 'granted') {
        return
      }
      const registration = await navigator.serviceWorker.ready
      const subscription = await registration.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: urlBase64ToBytes(pushPublicKey()),
      })
      const keys = subscriptionKeys(subscription)
      if (!keys) {
        return
      }
      await registerPhone({
        endpoint: subscription.endpoint,
        keys,
      })
      await phones.refetch()
    }

    if (kinds.isPending || phones.isPending) {
      return <LoadingState />
    }
    if (kinds.isError || phones.isError) {
      const error = kinds.isError ? kinds.error : phones.error
      if (isAxiosError(error) && error.response?.status === 404) {
        return <p className="text-sm text-fg">{copy.notMember}</p>
      }
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => {
            void kinds.refetch()
            void phones.refetch()
          }}
        />
      )
    }

    const current = kinds.data

    function toggle(key: (typeof KIND_KEYS)[number]): void {
      const next: NotificationKinds = {
        booking: current.booking,
        waitlist: current.waitlist,
        payment: current.payment,
        promotion: current.promotion,
      }
      next[key] = !current[key]
      save.mutate(next)
    }

    return (
      <section
        className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
        aria-labelledby="member-app-notifications"
        data-testid={GymTestIds.MEMBER_APP_NOTIFICATIONS}
      >
        <h2
          id="member-app-notifications"
          className="text-lg font-semibold text-fg"
        >
          {copy.heading}
        </h2>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
        <p className="text-sm text-fg" role="status">
          {copy.emailFallback}
        </p>
        {emailOnly ? (
          <p className="text-sm text-fg-muted">{copy.emailOnly}</p>
        ) : (
          <Button type="button" variant="outline" onClick={() => void turnOn()}>
            {copy.turnOn}
          </Button>
        )}
        {KIND_KEYS.map(key => (
          <label
            key={key}
            className="flex items-center gap-3 text-sm font-medium text-fg"
          >
            <input
              type="checkbox"
              className="h-4 w-4 rounded accent-accent focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
              checked={current[key]}
              disabled={save.isPending}
              onChange={() => toggle(key)}
            />
            {copy.kinds[key]}
          </label>
        ))}
        {save.isError ? (
          <p
            role="alert"
            className="text-sm text-danger-600 dark:text-danger-400"
          >
            {copy.saveFailed}
          </p>
        ) : null}
      </section>
    )
  }
