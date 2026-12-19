/** Point of sale (spec 010 slice S9). Amounts are minor units of `currency`. */

export type SaleState = 'open' | 'awaitingReader' | 'completed' | 'cancelled'

export type SaleLineKind =
  'dropIn' | 'classPack' | 'membership' | 'product' | 'other'

export interface SaleLineDto {
  kind: SaleLineKind
  refId: string
  sizeId?: string | null
  description: string
  quantity: number
  unitPrice: number
  amount: number
  /** Basis points. */
  taxRate: number
  taxAmount: number
  membershipId?: string | null
}

export interface SaleDto {
  id: string
  locationId: string
  tillDayId: string
  memberId?: string | null
  memberName?: string | null
  lines: SaleLineDto[]
  taxTotal: number
  total: number
  currency: string
  state: SaleState
  method?: 'cash' | 'terminal' | null
  paymentId?: string | null
  readerId?: string | null
  invoiceId: string
  /** Why the last card attempt failed; the sale is open again. */
  failureCode?: string | null
  at: string
  completedAt?: string | null
  receiptSentAt?: string | null
  version: number
}

export interface SaleLineCommand {
  kind: SaleLineKind
  refId: string
  sizeId?: string | null
  quantity: number
}

export interface StartSaleCommand {
  locationId: string
  memberId?: string | null
  lines: SaleLineCommand[]
}

export interface CardPaymentCommand {
  readerId: string
}

export interface ReceiptCommand {
  email?: string | null
}

export interface TillDayDto {
  /** Absent until the day's first sale opens it. */
  id?: string | null
  locationId: string
  day: string
  state: 'open' | 'closed'
  currency: string
  salesCount: number
  pendingSales: number
  cardTotal: number
  cashTotal: number
  refunds: number
  cashRefunds: number
  openingFloat: number
  expectedCash: number
  cashCounted?: number | null
  /** Counted less expected; negative when short. */
  difference?: number | null
  openedAt?: string | null
  closedAt?: string | null
  version: number
}

export interface CloseTillDayCommand {
  openingFloat: number
  cashCounted: number
  version: number
}

export interface PosItemDto {
  id: string
  locationId: string
  name: string
  price: number
  taxRate: number
  active: boolean
  version: number
}

export interface SavePosItemCommand {
  locationId: string
  name: string
  price: number
  taxRate: number
  active: boolean
  version?: number | null
}

export interface PosReaderDto {
  id: string
  locationId: string
  label: string
  processorRef: string
  deviceType?: string | null
}

export interface PairReaderCommand {
  locationId: string
  label: string
  processorRef: string
}

export interface PosPlanDto {
  id: string
  name: string
  saleKind: 'dropIn' | 'classPack' | 'membership'
  price: number
}

export interface PosSizeDto {
  sizeId: string
  available: number
}

export interface PosProductDto {
  id: string
  name: string
  price: number
  sizes: PosSizeDto[]
}

export interface PosCatalogueDto {
  locationId: string
  currency: string
  plans: PosPlanDto[]
  products: PosProductDto[]
  items: PosItemDto[]
  readers: PosReaderDto[]
}
