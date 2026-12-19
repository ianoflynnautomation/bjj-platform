import type { GeoCoordinatesDto } from './common'

/** The location created for records that had none (spec 007, the data move). */
export const BOOTSTRAP_LOCATION_ID = 'bbbbbbbbbbbbbbbbbbbbbbbb'

export type LocationState = 'OPEN' | 'CLOSED'

export interface LocationAddress {
  street: string
  postcode: string
  city: string
  region?: string | null
  country: string
}

export interface LocationDto {
  id: string
  name: string
  address: LocationAddress
  coordinates?: GeoCoordinatesDto | null
  timeZone: string
  currency: string
  state: LocationState
  closedAt?: string | null
  version: number
}

export interface CreateLocationCommand {
  name: string
  address: LocationAddress
  timeZone: string
  currency: string
}

export interface UpdateLocationCommand extends CreateLocationCommand {
  version: number
}

/** Where the organisation's takings are paid (spec 007 slice 6). */
export type PaymentMode = 'CENTRAL' | 'PER_LOCATION'

/** How far a payee's Stripe account has got (#9120). */
export type PayeeState = 'NOT_CONNECTED' | 'PENDING' | 'CONNECTED'

/** One account money can be paid into: the central one (no locationId) or a location's. */
export interface PayeeDto {
  locationId?: string | null
  name: string
  state: PayeeState
  stripeAccountId?: string | null
  locationState?: LocationState | null
  /** Nothing can be sold here until this account is connected (#9123). */
  sellingBlocked: boolean
}

export interface PaymentSettingsDto {
  mode: PaymentMode
  /** The platform fee; 0 is 0% (FR-011). */
  feeBasisPoints: number
  central: PayeeDto
  locations: PayeeDto[]
  version: number
}

export interface OnboardingLinkDto {
  url: string
}

/** The last day of the financial year; 31 December until the owner sets another (spec 010 slice S11). */
export interface FinancialYearEnd {
  month: number
  day: number
}

/** What an owner reads at `/organisation/admin`. */
export interface OrganisationAdminDto {
  slug: string
  name: string
  logoUrl?: string
  faviconUrl?: string
  contactEmail: string
  paymentMode: PaymentMode
  financialYearEnd: FinancialYearEnd
  version: number
}

export interface FinancialYearEndCommand {
  month: number
  day: number
  version: number
}

export interface SwitchPaymentModeCommand {
  mode: PaymentMode
  confirm: boolean
  version: number
}
