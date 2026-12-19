import type {
  PosCatalogueDto,
  SaleLineCommand,
  SaleLineKind,
} from '@/types/pos'

export { formatAmount } from '@/features/billing/utils/billing-format'
export { fill, problemType } from '@/features/booking/utils/booking-format'

/** Plan kinds are sold to a member (#9252). */
export const PLAN_KINDS: readonly SaleLineKind[] = [
  'dropIn',
  'classPack',
  'membership',
]

/** An amount typed at the desk, such as `50` or `50.00`, in minor units; null when it is not one. */
export function parseAmount(text: string): number | null {
  const trimmed = text.trim()
  if (!/^\d{1,7}(?:\.\d{1,2})?$/u.test(trimmed)) {
    return null
  }
  const [whole = '0', part = ''] = trimmed.split('.')
  return Number(whole) * 100 + Number(part.padEnd(2, '0'))
}

/** Basis points as a percentage, such as `2300` → `23`. */
export function formatRate(basisPoints: number): string {
  return String(basisPoints / 100)
}

/** One thing the desk can add, as a `<select>` value and a sale line. */
export interface Choice {
  value: string
  label: string
  line: Omit<SaleLineCommand, 'quantity'>
  price: number
  /** On the shelf, for a merch size. */
  available?: number
}

/** Every plan, merch size and item at the location, in that order. */
export function choicesFrom(catalogue: PosCatalogueDto): Choice[] {
  const plans = catalogue.plans.map(plan => ({
    value: `plan:${plan.id}`,
    label: plan.name,
    line: { kind: plan.saleKind, refId: plan.id },
    price: plan.price,
  }))
  const products = catalogue.products.flatMap(product =>
    product.sizes.map(size => ({
      value: `product:${product.id}:${size.sizeId}`,
      label: `${product.name} (${size.sizeId})`,
      line: {
        kind: 'product' as const,
        refId: product.id,
        sizeId: size.sizeId,
      },
      price: product.price,
      available: size.available,
    }))
  )
  const items = catalogue.items
    .filter(item => item.active)
    .map(item => ({
      value: `other:${item.id}`,
      label: item.name,
      line: { kind: 'other' as const, refId: item.id },
      price: item.price,
    }))
  return [...plans, ...products, ...items]
}
