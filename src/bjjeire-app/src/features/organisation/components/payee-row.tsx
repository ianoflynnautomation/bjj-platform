import type { JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { PaymentsTestIds } from '@/constants/organisationDataTestIds'
import type { PayeeDto } from '@/types/organisation'

const copy = uiContent.payments

interface PayeeRowProps {
  payee: PayeeDto
  isStarting: boolean
  onConnect: (locationId: string | null) => void
}

/** One account money can be paid into, how far it has got, and the way to connect it (#9120, #9123). */
export const PayeeRow = function PayeeRow({
  payee,
  isStarting,
  onConnect,
}: PayeeRowProps): JSX.Element {
  const closed = payee.locationState === 'CLOSED'
  return (
    <li
      className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
      data-testid={PaymentsTestIds.PAYEE}
    >
      <div className="space-y-1">
        <p className="font-semibold text-fg">
          {closed
            ? `${payee.name} (${copy.locations.closedSuffix})`
            : payee.name}
        </p>
        <p
          className="text-sm text-fg-muted"
          data-testid={PaymentsTestIds.PAYEE_STATE}
        >
          {copy.states[payee.state]}
        </p>
        {payee.sellingBlocked && (
          <p
            className="text-sm text-danger-600 dark:text-danger-400"
            data-testid={PaymentsTestIds.BLOCKED}
          >
            {copy.blocked.replace('{location}', payee.name)}
          </p>
        )}
      </div>
      {payee.state !== 'CONNECTED' && !closed && (
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={isStarting}
          onClick={() => onConnect(payee.locationId ?? null)}
          data-testid={PaymentsTestIds.CONNECT}
        >
          {isStarting
            ? copy.connecting
            : payee.state === 'PENDING'
              ? copy.resume
              : copy.connect}
        </Button>
      )}
    </li>
  )
}
