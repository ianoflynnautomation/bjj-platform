import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { BookingTestIds } from '@/constants/bookingDataTestIds'
import type { BookingRulesDto, LateRule } from '@/types/booking'
import { useBookingRules, useSaveBookingRules } from '../hooks/useBooking'
import { fill } from '../utils/booking-format'

const copy = uiContent.booking.admin
const LATE_RULES: LateRule[] = ['none', 'useCredit', 'fee']

function whole(text: string, min: number, max: number): number | null {
  if (!/^\d+$/u.test(text.trim())) {
    return null
  }
  const value = Number(text.trim())
  return value >= min && value <= max ? value : null
}

interface RulesEditorProps {
  locationId: string
  rules: BookingRulesDto
}

const RulesEditor = function RulesEditor({
  locationId,
  rules,
}: RulesEditorProps): JSX.Element {
  const save = useSaveBookingRules(locationId)
  const [window, setWindow] = useState(String(rules.cancelWindowHours))
  const [lateRule, setLateRule] = useState<string>(rules.lateRule)
  const [lateFee, setLateFee] = useState(String(rules.lateFee))
  const [cutOff, setCutOff] = useState(String(rules.waitlistCutOffHours))
  const [trialLimit, setTrialLimit] = useState(String(rules.trialLimit))
  const [message, setMessage] = useState<string | null>(null)
  const [saved, setSaved] = useState<string | null>(null)

  function submit(): void {
    const cancelWindowHours = whole(window, 0, 168)
    const fee = whole(lateFee, 0, 100000)
    const waitlistCutOffHours = whole(cutOff, 0, 168)
    const trials = whole(trialLimit, 1, 10)
    if (
      cancelWindowHours === null ||
      fee === null ||
      waitlistCutOffHours === null ||
      trials === null
    ) {
      setMessage(copy.rulesInvalid)
      setSaved(null)
      return
    }
    setMessage(null)
    save.mutate(
      {
        cancelWindowHours,
        lateRule: lateRule as LateRule,
        lateFee: fee,
        waitlistCutOffHours,
        trialLimit: trials,
        version: rules.version,
      },
      {
        onSuccess: result => setSaved(result.description),
        onError: () => {
          setSaved(null)
          setMessage(copy.rulesFailed)
        },
      }
    )
  }

  return (
    <div className="space-y-4">
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      {saved !== null && (
        <p
          role="status"
          className="text-sm text-fg"
          data-testid={BookingTestIds.RULES_SAVED}
        >
          {fill(copy.rulesSaved, { description: saved })}
        </p>
      )}
      <FormField
        id="booking-cancel-window"
        label={copy.cancelWindow}
        inputMode="numeric"
        value={window}
        onChange={setWindow}
      />
      <SelectField
        id="booking-late-rule"
        label={copy.lateRule}
        value={lateRule}
        onChange={setLateRule}
        options={LATE_RULES.map(rule => ({
          value: rule,
          label: copy.lateRules[rule] ?? rule,
        }))}
        placeholder={copy.lateRule}
      />
      {lateRule === 'fee' && (
        <FormField
          id="booking-late-fee"
          label={copy.lateFee}
          inputMode="numeric"
          value={lateFee}
          onChange={setLateFee}
        />
      )}
      <FormField
        id="booking-waitlist-cut-off"
        label={copy.waitlistCutOff}
        inputMode="numeric"
        value={cutOff}
        onChange={setCutOff}
      />
      <FormField
        id="booking-trial-limit"
        label={copy.trialLimit}
        inputMode="numeric"
        value={trialLimit}
        onChange={setTrialLimit}
      />
      <Button
        type="button"
        onClick={submit}
        disabled={save.isPending}
        data-testid={BookingTestIds.RULES_SAVE}
      >
        {save.isPending ? copy.rulesSaving : copy.rulesSave}
      </Button>
    </div>
  )
}

interface BookingRulesFormProps {
  locationId: string
}

/** One location's cancellation window, late rule, waitlist cut-off and trial limit (#9242). */
export const BookingRulesForm = function BookingRulesForm({
  locationId,
}: BookingRulesFormProps): JSX.Element {
  const rules = useBookingRules(locationId)
  return (
    <div className="space-y-3">
      <h2 className="text-lg font-semibold text-fg">{copy.rulesHeading}</h2>
      {rules.isPending && <LoadingState message={copy.rulesHeading} />}
      {rules.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void rules.refetch()}
        />
      )}
      {rules.data && <RulesEditor locationId={locationId} rules={rules.data} />}
    </div>
  )
}
