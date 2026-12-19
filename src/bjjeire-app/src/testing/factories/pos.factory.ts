import type {
  PosCatalogueDto,
  PosReaderDto,
  SaleDto,
  SaleLineDto,
  TillDayDto,
} from '@/types/pos'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

export const SALE_ID = 'c90000000000000000000001'
export const TILL_DAY_ID = 'c91000000000000000000001'
export const READER_ID = 'c92000000000000000000001'
export const DROP_IN_PLAN_ID = 'c20000000000000000000009'
export const RASH_GUARD_ID = 'c30000000000000000000001'
export const WATER_ID = 'c93000000000000000000001'

export function createReader(
  overrides: Partial<PosReaderDto> = {}
): PosReaderDto {
  return {
    id: READER_ID,
    locationId: BOOTSTRAP_LOCATION_ID,
    label: 'Front desk reader',
    processorRef: 'tmr_simulated_desk',
    deviceType: 'simulated_wisepos_e',
    ...overrides,
  }
}

export function createCatalogue(
  overrides: Partial<PosCatalogueDto> = {}
): PosCatalogueDto {
  return {
    locationId: BOOTSTRAP_LOCATION_ID,
    currency: 'EUR',
    plans: [
      { id: DROP_IN_PLAN_ID, name: 'Drop-in', saleKind: 'dropIn', price: 2000 },
    ],
    products: [
      {
        id: RASH_GUARD_ID,
        name: 'Rash guard',
        price: 2500,
        sizes: [{ sizeId: 'M', available: 5 }],
      },
    ],
    items: [
      {
        id: WATER_ID,
        locationId: BOOTSTRAP_LOCATION_ID,
        name: 'Water',
        price: 200,
        taxRate: 2300,
        active: true,
        version: 0,
      },
    ],
    readers: [createReader()],
    ...overrides,
  }
}

export function createSaleLine(
  overrides: Partial<SaleLineDto> = {}
): SaleLineDto {
  return {
    kind: 'dropIn',
    refId: DROP_IN_PLAN_ID,
    sizeId: null,
    description: 'Drop-in',
    quantity: 1,
    unitPrice: 2000,
    amount: 2000,
    taxRate: 900,
    taxAmount: 165,
    membershipId: 'c94000000000000000000001',
    ...overrides,
  }
}

export function createSale(overrides: Partial<SaleDto> = {}): SaleDto {
  return {
    id: SALE_ID,
    locationId: BOOTSTRAP_LOCATION_ID,
    tillDayId: TILL_DAY_ID,
    memberId: 'c10000000000000000000001',
    memberName: 'Aoife Byrne',
    lines: [createSaleLine()],
    taxTotal: 165,
    total: 2000,
    currency: 'EUR',
    state: 'open',
    method: null,
    paymentId: null,
    readerId: null,
    invoiceId: 'c95000000000000000000001',
    failureCode: null,
    at: '2026-05-31T10:00:00Z',
    completedAt: null,
    receiptSentAt: null,
    version: 0,
    ...overrides,
  }
}

export function createTillDay(overrides: Partial<TillDayDto> = {}): TillDayDto {
  return {
    id: TILL_DAY_ID,
    locationId: BOOTSTRAP_LOCATION_ID,
    day: '2026-05-31',
    state: 'open',
    currency: 'EUR',
    salesCount: 2,
    pendingSales: 0,
    cardTotal: 3000,
    cashTotal: 1000,
    refunds: 200,
    cashRefunds: 200,
    openingFloat: 0,
    expectedCash: 800,
    cashCounted: null,
    difference: null,
    openedAt: '2026-05-31T09:00:00Z',
    closedAt: null,
    version: 3,
    ...overrides,
  }
}
