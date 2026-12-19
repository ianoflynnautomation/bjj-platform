import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import { uiContent } from '@/config/ui-content'
import { PosTestIds } from '@/constants/posDataTestIds'
import { useMembers } from '@/features/gym/hooks/useGymAdmin'
import type { PosCatalogueDto, SaleDto, SaleLineCommand } from '@/types/pos'
import { useStartSale } from '../hooks/usePos'
import {
  PLAN_KINDS,
  choicesFrom,
  fill,
  formatAmount,
  problemType,
} from '../utils/pos-format'

const copy = uiContent.pos.builder

interface BasketLine {
  value: string
  label: string
  line: SaleLineCommand
  price: number
}

function refusal(error: unknown): string {
  switch (problemType(error)) {
    case 'urn:bjjeire:out-of-stock':
      return copy.outOfStock
    case 'urn:bjjeire:till-closed':
      return copy.tillClosed
    default:
      return copy.failed
  }
}

interface SaleBuilderProps {
  locationId: string
  catalogue: PosCatalogueDto
  onStarted: (sale: SaleDto) => void
}

/** Pick what is sold, and who to, then let the API work out the total with tax (#9250). */
export const SaleBuilder = function SaleBuilder({
  locationId,
  catalogue,
  onStarted,
}: SaleBuilderProps): JSX.Element {
  const members = useMembers(false)
  const start = useStartSale()
  const choices = choicesFrom(catalogue)
  const [memberId, setMemberId] = useState('')
  const [chosen, setChosen] = useState('')
  const [quantity, setQuantity] = useState('1')
  const [basket, setBasket] = useState<BasketLine[]>([])
  const [message, setMessage] = useState<string | null>(null)

  function add(): void {
    const choice = choices.find(option => option.value === chosen)
    const count = Number(quantity)
    if (!choice || !Number.isInteger(count) || count < 1 || count > 10) {
      return
    }
    const plan = PLAN_KINDS.includes(choice.line.kind)
    setBasket([
      ...basket.filter(row => row.value !== choice.value),
      {
        value: choice.value,
        label: choice.label,
        line: { ...choice.line, quantity: plan ? 1 : count },
        price: choice.price,
      },
    ])
    setChosen('')
    setQuantity('1')
  }

  function submit(): void {
    const needsMember = basket.some(row => PLAN_KINDS.includes(row.line.kind))
    if (needsMember && memberId === '') {
      setMessage(copy.memberRequired)
      return
    }
    setMessage(null)
    start.mutate(
      {
        locationId,
        memberId: memberId === '' ? null : memberId,
        lines: basket.map(row => row.line),
      },
      {
        onSuccess: sale => {
          setBasket([])
          onStarted(sale)
        },
        onError: error => setMessage(refusal(error)),
      }
    )
  }

  return (
    <section
      className="space-y-4 rounded-lg border bg-surface-solid p-4 shadow-card"
      data-testid={PosTestIds.BUILDER}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      <SelectField
        id="pos-member"
        label={copy.member}
        value={memberId}
        onChange={setMemberId}
        options={(members.data?.data ?? []).map(member => ({
          value: member.id,
          label: member.name,
        }))}
        placeholder={copy.memberPlaceholder}
      />
      <p className="text-sm text-fg-subtle">{copy.memberHint}</p>
      <div className="grid gap-3 sm:grid-cols-[1fr_8rem_auto] sm:items-end">
        <SelectField
          id="pos-item"
          label={copy.item}
          value={chosen}
          onChange={setChosen}
          options={choices.map(choice => ({
            value: choice.value,
            label:
              choice.available === undefined
                ? `${choice.label} · ${formatAmount(choice.price, catalogue.currency)}`
                : `${choice.label} · ${formatAmount(choice.price, catalogue.currency)} · ${fill(copy.available, { count: String(choice.available) })}`,
          }))}
          placeholder={copy.itemPlaceholder}
        />
        <FormField
          id="pos-quantity"
          label={copy.quantity}
          value={quantity}
          onChange={setQuantity}
          inputMode="numeric"
        />
        <Button
          type="button"
          variant="outline"
          disabled={chosen === ''}
          onClick={add}
          data-testid={PosTestIds.ADD_LINE}
        >
          {copy.add}
        </Button>
      </div>
      <ul aria-label={copy.basketLabel} className="divide-y">
        {basket.length === 0 && (
          <li className="py-2 text-sm text-fg-muted">{copy.empty}</li>
        )}
        {basket.map(row => (
          <li
            key={row.value}
            className="flex items-center justify-between gap-3 py-2"
            data-testid={PosTestIds.BASKET_LINE}
          >
            <span className="text-sm text-fg">
              {row.line.quantity} × {row.label} ·{' '}
              {formatAmount(row.price * row.line.quantity, catalogue.currency)}
            </span>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() =>
                setBasket(basket.filter(other => other.value !== row.value))
              }
            >
              {fill(copy.remove, { name: row.label })}
            </Button>
          </li>
        ))}
      </ul>
      {message !== null && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {message}
        </p>
      )}
      <Button
        type="button"
        disabled={basket.length === 0 || start.isPending}
        onClick={submit}
        data-testid={PosTestIds.START}
      >
        {start.isPending ? copy.starting : copy.start}
      </Button>
    </section>
  )
}
