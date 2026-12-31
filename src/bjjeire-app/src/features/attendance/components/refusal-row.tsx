import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { KioskTestIds } from '@/constants/kioskDataTestIds'
import { refusalReason } from '@/features/access/utils/refusal-reason'
import type { RefusalDto } from '@/types/kiosk'
import { useOverrideRefusal } from '../hooks/use-attendance'
import { classLabel } from '../utils/attendance-format'

const copy = uiContent.kiosk.attendance.refusals

interface RefusalRowProps {
  refusal: RefusalDto
  onLetIn: (name: string) => void
}

export const RefusalRow = function RefusalRow({
  refusal,
  onLetIn,
}: RefusalRowProps): JSX.Element {
  const override = useOverrideRefusal()
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [missing, setMissing] = useState(false)
  const name = refusal.memberName ?? copy.memberFallback

  function submit(): void {
    const trimmed = reason.trim()
    setMissing(trimmed === '')
    if (trimmed === '' || override.isPending) {
      return
    }
    override.mutate(
      { id: refusal.id, reason: trimmed },
      { onSuccess: () => onLetIn(name) }
    )
  }

  return (
    <li
      className="space-y-2 text-sm text-fg"
      data-testid={KioskTestIds.REFUSAL_ROW}
    >
      <p>
        <span className="font-semibold">{name}</span>
        <span className="text-fg-muted">
          {` ${classLabel(refusal)}. ${refusalReason(refusal.reason)}`}
        </span>
      </p>
      {!open && (
        <Button
          type="button"
          variant="outline"
          size="sm"
          aria-label={copy.openLabel(name)}
          onClick={() => setOpen(true)}
          data-testid={KioskTestIds.OVERRIDE_OPEN}
        >
          {copy.open}
        </Button>
      )}
      {open && (
        <form
          className="max-w-lg space-y-3"
          onSubmit={event => {
            event.preventDefault()
            submit()
          }}
        >
          <FormField
            id={`override-reason-${refusal.id}`}
            label={copy.reason}
            value={reason}
            onChange={setReason}
          />
          {(missing || override.isError) && (
            <p
              role="alert"
              className="text-sm text-danger-600 dark:text-danger-400"
            >
              {missing ? copy.reasonRequired : copy.failed}
            </p>
          )}
          <div className="flex gap-3">
            <Button
              type="submit"
              disabled={override.isPending}
              data-testid={KioskTestIds.OVERRIDE_SUBMIT}
            >
              {override.isPending ? copy.submitting : copy.submit}
            </Button>
            <Button
              type="button"
              variant="outline"
              onClick={() => setOpen(false)}
            >
              {copy.cancel}
            </Button>
          </div>
        </form>
      )}
    </li>
  )
}
