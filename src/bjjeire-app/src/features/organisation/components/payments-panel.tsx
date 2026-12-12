import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { uiContent } from '@/config/ui-content'
import { PaymentsTestIds } from '@/constants/organisationDataTestIds'
import { goToStripeOnboarding } from '@/lib/checkout-redirect'
import type { PaymentSettingsDto } from '@/types/organisation'
import { startOnboarding, switchPaymentMode } from '../api/organisation-api'
import { PAYMENTS_KEY } from '../api/query-keys'
import { usePaymentSettings } from '../hooks/usePaymentSettings'
import { problemMessage } from '../utils/problem-message'
import { PayeeRow } from './payee-row'
import { PaymentModeSwitch } from './payment-mode-switch'

const copy = uiContent.payments

/** Basis points as the owner reads them: 0 is "0%", 125 is "1.25%" (FR-011). */
function percent(basisPoints: number): string {
  return `${basisPoints / 100}%`
}

/**
 * The owner's payment accounts (spec 007 slice 6): where takings are paid,
 * the platform fee, each account's state, and the switch between one central
 * account and one per location.
 */
export const PaymentsPanel = function PaymentsPanel(): JSX.Element {
  const queryClient = useQueryClient()
  const settings = usePaymentSettings()
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [starting, setStarting] = useState<string | null>(null)

  const onboard = useMutation({
    mutationFn: startOnboarding,
    onSuccess: link => {
      if (!goToStripeOnboarding(link.url)) {
        setStarting(null)
        setError(copy.errors.notStripe)
      }
    },
    onError: failure => {
      setStarting(null)
      setError(problemMessage(failure))
    },
  })
  const switchMode = useMutation({
    mutationFn: switchPaymentMode,
    onSuccess: saved => {
      queryClient.setQueryData<PaymentSettingsDto>(PAYMENTS_KEY, saved)
      setNotice(copy.switch.saved)
    },
    onError: failure => setError(problemMessage(failure)),
  })

  function connect(locationId: string | null): void {
    setError(null)
    setNotice(null)
    setStarting(locationId ?? 'central')
    onboard.mutate(locationId)
  }

  const data = settings.data
  return (
    <div className="space-y-8" data-testid={PaymentsTestIds.ROOT}>
      <div className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {copy.heading}
        </h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </div>

      {settings.isError && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={PaymentsTestIds.ERROR}
        >
          {copy.loadFailed}
        </p>
      )}

      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      {notice && (
        <p role="status" data-testid={PaymentsTestIds.NOTICE}>
          {notice}
        </p>
      )}

      {data && (
        <>
          <dl className="grid gap-4 sm:grid-cols-2">
            <div>
              <dt className="text-sm text-fg-muted">{copy.fee.label}</dt>
              <dd
                className="text-xl font-semibold text-fg"
                data-testid={PaymentsTestIds.FEE}
              >
                {percent(data.feeBasisPoints)}
              </dd>
              <dd className="text-xs text-fg-subtle">{copy.fee.hint}</dd>
            </div>
            <div>
              <dt className="text-sm text-fg-muted">{copy.mode.label}</dt>
              <dd
                className="text-xl font-semibold text-fg"
                data-testid={PaymentsTestIds.MODE}
              >
                {copy.mode[data.mode]}
              </dd>
            </div>
          </dl>

          <section className="space-y-2">
            <h2 className="text-lg font-semibold text-fg">
              {copy.central.heading}
            </h2>
            <p className="text-sm text-fg-subtle">
              {data.mode === 'CENTRAL' && data.central.state !== 'CONNECTED'
                ? copy.beforeConnection
                : copy.central.hint}
            </p>
            <ul className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline">
              <PayeeRow
                payee={data.central}
                isStarting={starting === 'central'}
                onConnect={connect}
              />
            </ul>
          </section>

          <section className="space-y-2">
            <h2 className="text-lg font-semibold text-fg">
              {copy.locations.heading}
            </h2>
            <p className="text-sm text-fg-subtle">{copy.locations.hint}</p>
            <ul className="divide-y divide-hairline rounded-xl bg-surface-solid ring-1 ring-hairline">
              {data.locations.map(payee => (
                <PayeeRow
                  key={payee.locationId ?? payee.name}
                  payee={payee}
                  isStarting={starting === payee.locationId}
                  onConnect={connect}
                />
              ))}
            </ul>
          </section>

          <PaymentModeSwitch
            key={`${data.mode}-${data.version}`}
            settings={data}
            isSaving={switchMode.isPending}
            onSwitch={mode => {
              setError(null)
              setNotice(null)
              switchMode.mutate({ mode, confirm: true, version: data.version })
            }}
          />
        </>
      )}
    </div>
  )
}
