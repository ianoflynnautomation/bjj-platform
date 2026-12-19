import { useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { FormField } from '@/components/ui/form/form-field'
import { uiContent } from '@/config/ui-content'
import { PosTestIds } from '@/constants/posDataTestIds'
import type { PosCatalogueDto } from '@/types/pos'
import { useCreateItem, usePairReader } from '../hooks/usePos'
import { formatAmount, formatRate, parseAmount } from '../utils/pos-format'

const copy = uiContent.pos.setup
const ALERT = 'text-sm text-danger-600 dark:text-danger-400'

interface TillSetupProps {
  locationId: string
  catalogue: PosCatalogueDto
}

/** Other items, such as drinks, and the card readers at a location: owners and managers. */
export const TillSetup = function TillSetup({
  locationId,
  catalogue,
}: TillSetupProps): JSX.Element {
  const createItem = useCreateItem()
  const pair = usePairReader()
  const [name, setName] = useState('')
  const [price, setPrice] = useState('')
  const [rate, setRate] = useState('23')
  const [label, setLabel] = useState('')
  const [ref, setRef] = useState('')
  const [itemMessage, setItemMessage] = useState<string | null>(null)
  const [readerMessage, setReaderMessage] = useState<string | null>(null)

  function addItem(): void {
    const minor = parseAmount(price)
    const percent = Number(rate)
    if (
      name.trim() === '' ||
      minor === null ||
      !Number.isFinite(percent) ||
      percent < 0 ||
      percent > 100
    ) {
      setItemMessage(copy.itemInvalid)
      return
    }
    createItem.mutate(
      {
        locationId,
        name: name.trim(),
        price: minor,
        taxRate: Math.round(percent * 100),
        active: true,
      },
      {
        onSuccess: () => {
          setName('')
          setPrice('')
          setItemMessage(copy.itemAdded)
        },
        onError: () => setItemMessage(copy.itemInvalid),
      }
    )
  }

  function pairReader(): void {
    pair.mutate(
      { locationId, label: label.trim(), processorRef: ref.trim() },
      {
        onSuccess: () => {
          setLabel('')
          setRef('')
          setReaderMessage(copy.paired)
        },
        onError: () => setReaderMessage(copy.pairFailed),
      }
    )
  }

  return (
    <section
      className="space-y-6 rounded-lg border bg-surface-solid p-4 shadow-card"
      data-testid={PosTestIds.SETUP}
    >
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      <div className="space-y-3">
        <h3 className="font-semibold text-fg">{copy.itemsHeading}</h3>
        <ul className="text-sm text-fg-muted">
          {catalogue.items.map(item => (
            <li key={item.id}>
              {item.name} · {formatAmount(item.price, catalogue.currency)} ·{' '}
              {formatRate(item.taxRate)}%
            </li>
          ))}
        </ul>
        <div className="grid gap-3 sm:grid-cols-3">
          <FormField
            id="pos-item-name"
            label={copy.itemName}
            value={name}
            onChange={setName}
          />
          <FormField
            id="pos-item-price"
            label={copy.itemPrice}
            inputMode="decimal"
            value={price}
            onChange={setPrice}
          />
          <FormField
            id="pos-item-tax"
            label={copy.itemTax}
            inputMode="decimal"
            value={rate}
            onChange={setRate}
          />
        </div>
        <Button
          type="button"
          variant="outline"
          disabled={createItem.isPending}
          onClick={addItem}
          data-testid={PosTestIds.ADD_ITEM}
        >
          {copy.addItem}
        </Button>
        {itemMessage !== null && (
          <p role="status" className="text-sm text-fg">
            {itemMessage}
          </p>
        )}
      </div>
      <div className="space-y-3">
        <h3 className="font-semibold text-fg">{copy.readersHeading}</h3>
        <ul className="text-sm text-fg-muted">
          {catalogue.readers.map(reader => (
            <li key={reader.id}>
              {reader.label} · {reader.processorRef}
            </li>
          ))}
        </ul>
        <div className="grid gap-3 sm:grid-cols-2">
          <FormField
            id="pos-reader-label"
            label={copy.readerLabel}
            value={label}
            onChange={setLabel}
          />
          <FormField
            id="pos-reader-ref"
            label={copy.readerRef}
            hint={copy.readerRefHint}
            value={ref}
            onChange={setRef}
          />
        </div>
        <Button
          type="button"
          variant="outline"
          disabled={pair.isPending || label.trim() === '' || ref.trim() === ''}
          onClick={pairReader}
          data-testid={PosTestIds.PAIR_READER}
        >
          {copy.pair}
        </Button>
        {readerMessage !== null && (
          <p
            role={pair.isError ? 'alert' : 'status'}
            className={pair.isError ? ALERT : 'text-sm text-fg'}
          >
            {readerMessage}
          </p>
        )}
      </div>
    </section>
  )
}
