/** Gym billing (spec 010 slice S6). Amounts are minor units of `currency`. */

export interface InvoiceLineDto {
  kind: string
  refId: string
  memberId: string
  description: string
  amount: number
  taxRate: number
  taxAmount: number
}

export interface AppliedDiscountDto {
  discountId: string
  name: string
  memberId: string
  refId: string
  amount: number
}

export interface ChargeAttemptDto {
  at: string
  paymentId?: string
  outcome: string
  failureCode?: string
}

export interface InvoiceDto {
  id: string
  payerId: string
  locationId: string
  periodStart: string
  dueOn: string
  issuedAt: string
  status: string
  lines: InvoiceLineDto[]
  discounts: AppliedDiscountDto[]
  taxTotal: number
  total: number
  refunded: number
  currency: string
  attempts: ChargeAttemptDto[]
  nextAttemptOn?: string
}

export interface BillingPaymentDto {
  id: string
  invoiceId?: string
  membershipId?: string
  memberId?: string
  locationId: string
  processor: string
  method?: string
  amount: number
  currency: string
  status: string
  failureCode?: string
  at?: string
}

export interface BillingRefundDto {
  id: string
  paymentId: string
  invoiceId?: string
  amount: number
  currency: string
  reason?: string
  status: string
  at: string
}

export interface BillingHistoryDto {
  memberId: string
  invoices: InvoiceDto[]
  payments: BillingPaymentDto[]
  refunds: BillingRefundDto[]
}

export interface BillingRefundCommand {
  amount: number
  reason?: string
}

export interface DiscountDto {
  id: string
  name: string
  code?: string
  kind: 'percent' | 'amount'
  value: number
  periods?: number
  planIds: string[]
  active: boolean
  version: number
}

export interface SaveDiscountCommand {
  name: string
  code?: string
  kind: 'percent' | 'amount'
  value: number
  periods?: number
  planIds: string[]
  active: boolean
  version?: number
}

export interface BillingSettingsDto {
  locationId: string
  pricesIncludeTax: boolean
  taxRates: Record<string, number>
  retryDays: number[]
  methods: string[]
  version: number
}

export interface SaveBillingSettingsCommand {
  pricesIncludeTax: boolean
  taxRates: Record<string, number>
  retryDays: number[]
  methods: string[]
}

export interface MyBillingDto {
  payerId?: string
  paymentMethod?: string
  invoices: InvoiceDto[]
  payments: BillingPaymentDto[]
}

export interface HostedPageDto {
  url: string
}

export interface PlanPriceDto {
  locationId: string
  amount: number
  currency: string
}

/** A plan as the public `GET /api/v1/membership-plan` returns it. */
export interface PublicPlanDto {
  id: string
  name: string
  kind: string
  locationIds: string[]
  prices: PlanPriceDto[]
  period?: string
  signUpFee?: number
  trialDays: number
  active: boolean
}

export interface JoinMember {
  name: string
  email?: string
  dateOfBirth?: string
  self: boolean
}

export interface JoinCommand {
  locationId: string
  planId: string
  payer: { name: string; email: string }
  members: JoinMember[]
  waiver: { version: string; signedBy: string }
  discountCode?: string
}

export interface JoinResultDto {
  payerId: string
  memberIds: string[]
  membershipIds: string[]
  invoiceId?: string
  setupUrl: string
}
