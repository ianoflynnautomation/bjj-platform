import type {
  BillingHistoryDto,
  BillingPaymentDto,
  BillingSettingsDto,
  DiscountDto,
  InvoiceDto,
  MyBillingDto,
  PublicPlanDto,
} from '@/types/billing'
import type { PaginatedResponse } from '@/types/common'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

export const PAYER_ID = 'c20000000000000000000001'

export function createPublicPlan(
  overrides: Partial<PublicPlanDto> = {}
): PublicPlanDto {
  return {
    id: 'c30000000000000000000001',
    name: 'Adult monthly',
    kind: 'recurring',
    locationIds: [BOOTSTRAP_LOCATION_ID],
    prices: [
      { locationId: BOOTSTRAP_LOCATION_ID, amount: 7900, currency: 'EUR' },
    ],
    period: 'month',
    signUpFee: 2500,
    trialDays: 0,
    active: true,
    ...overrides,
  }
}

export function createPlanPage(
  plans: PublicPlanDto[]
): PaginatedResponse<PublicPlanDto> {
  return {
    data: plans,
    pagination: {
      totalItems: plans.length,
      currentPage: 1,
      pageSize: 100,
      totalPages: 1,
      hasNextPage: false,
      hasPreviousPage: false,
      nextPageUrl: null,
      previousPageUrl: null,
    },
  }
}

export function createInvoice(overrides: Partial<InvoiceDto> = {}): InvoiceDto {
  return {
    id: 'c40000000000000000000001',
    payerId: PAYER_ID,
    locationId: BOOTSTRAP_LOCATION_ID,
    periodStart: '2026-06-30',
    dueOn: '2026-06-30',
    issuedAt: '2026-06-30T06:00:00Z',
    status: 'paid',
    lines: [
      {
        kind: 'membership',
        refId: 'c50000000000000000000001',
        memberId: 'c10000000000000000000001',
        description: 'Adult monthly for Aoife Byrne',
        amount: 7000,
        taxRate: 0,
        taxAmount: 0,
      },
    ],
    discounts: [
      {
        discountId: 'c60000000000000000000001',
        name: 'Loyalty',
        memberId: 'c10000000000000000000001',
        refId: 'c50000000000000000000001',
        amount: 900,
      },
    ],
    taxTotal: 0,
    total: 7000,
    refunded: 0,
    currency: 'EUR',
    attempts: [
      {
        at: '2026-06-30T06:00:00Z',
        paymentId: 'c70000000000000000000001',
        outcome: 'failed',
        failureCode: 'expired_card',
      },
      {
        at: '2026-07-01T06:00:00Z',
        paymentId: 'c70000000000000000000002',
        outcome: 'succeeded',
      },
    ],
    ...overrides,
  }
}

export function createBillingPayment(
  overrides: Partial<BillingPaymentDto> = {}
): BillingPaymentDto {
  return {
    id: 'c70000000000000000000002',
    invoiceId: 'c40000000000000000000001',
    memberId: 'c10000000000000000000001',
    locationId: BOOTSTRAP_LOCATION_ID,
    processor: 'stripe',
    method: 'card',
    amount: 7000,
    currency: 'EUR',
    status: 'succeeded',
    at: '2026-07-01T06:00:00Z',
    ...overrides,
  }
}

export function createBillingHistory(
  overrides: Partial<BillingHistoryDto> = {}
): BillingHistoryDto {
  return {
    memberId: 'c10000000000000000000001',
    invoices: [createInvoice()],
    payments: [createBillingPayment()],
    refunds: [],
    ...overrides,
  }
}

export function createMyBilling(
  overrides: Partial<MyBillingDto> = {}
): MyBillingDto {
  return {
    payerId: PAYER_ID,
    paymentMethod: 'card',
    invoices: [
      createInvoice({ status: 'pastDue', nextAttemptOn: '2026-07-03' }),
    ],
    payments: [],
    ...overrides,
  }
}

export function createDiscount(
  overrides: Partial<DiscountDto> = {}
): DiscountDto {
  return {
    id: 'c60000000000000000000001',
    name: 'Spring offer',
    code: 'SPRING10',
    kind: 'percent',
    value: 1000,
    periods: 2,
    planIds: [],
    active: true,
    version: 0,
    ...overrides,
  }
}

export function createBillingSettings(
  overrides: Partial<BillingSettingsDto> = {}
): BillingSettingsDto {
  return {
    locationId: BOOTSTRAP_LOCATION_ID,
    pricesIncludeTax: true,
    taxRates: {},
    retryDays: [1, 3, 5, 7],
    methods: ['card', 'wallet'],
    version: 0,
    ...overrides,
  }
}
