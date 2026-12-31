import type { Belt, DivisionDto, Gender } from './competitions'

export type RegistrationStatus =
  'AWAITING_PAYMENT' | 'CONFIRMED' | 'CANCELLED' | 'EXPIRED'
export type PaymentStatus = 'PENDING' | 'PAID' | 'FAILED'
export type RefundStatus = 'PENDING' | 'REFUNDED' | 'FAILED'

/** Body of `POST /registration`. The amount is never sent: the API charges the competition's fee. */
export interface CreateRegistrationCommand {
  competitionId: string
  divisionId: string
  acceptPublicListing: boolean
  acceptTerms: boolean
}

/** Where to pay for a sign-up whose place is held. */
export interface RegistrationCheckoutDto {
  registrationId: string
  checkoutUrl: string
  holdExpiresAt: string
}

/** One of the signed-in competitor's own sign-ups. */
export interface RegistrationDto {
  id: string
  competitionId: string
  competitionSlug?: string | null
  competitionName?: string | null
  /** `YYYY-MM-DD`, Irish time. */
  competitionDate?: string | null
  /** Absent when the division was removed from the competition. */
  division?: DivisionDto | null
  status: RegistrationStatus
  amountCents: number
  currency?: string | null
  paymentStatus?: PaymentStatus | null
  refundStatus?: RefundStatus | null
  holdExpiresAt?: string | null
  refundableUntil?: string | null
  createdAt?: string | null
}

/** A competitor on a public list: name, academy and affiliation only. */
export interface ListedCompetitorDto {
  displayName: string
  academy?: string | null
  affiliation?: string | null
}

export interface DivisionCompetitorsDto {
  divisionId: string
  competitors: ListedCompetitorDto[]
}

/** What a cancellation did about the money (#5022, #5023). */
export interface CancellationDto {
  refunded: boolean
  refundAmountCents: number
  /** Absent when no refund; `FAILED` is shown as "refund pending". */
  refundStatus?: RefundStatus | null
}

/** Body of both division-change routes. */
export interface ChangeDivisionCommand {
  divisionId: string
}

/** Body of the organiser's cancel route. */
export interface AdminCancelCommand {
  refund: boolean
}

export type TeamKind = 'ACADEMY' | 'AFFILIATION'

/** Body of `POST /competition/{id}/team-merge`. */
export interface MergeTeamsCommand {
  kind: TeamKind
  fromKeys: string[]
  target: string
}

export interface TeamMergeDto {
  updated: number
}

/** One row of the organiser's sign-up list (FR-006). Never shown to the public. */
export interface AdminRegistrationDto {
  registrationId: string
  /** The competition the sign-up is for; the list across competitions links to it (#8003). */
  competitionId: string
  /** That competition's name; absent once the competition is gone (#8003). */
  competitionName?: string | null
  displayName?: string | null
  email?: string | null
  phone?: string | null
  dateOfBirth?: string | null
  gender?: Gender | null
  belt?: Belt | null
  academy?: string | null
  affiliation?: string | null
  academyKey?: string | null
  affiliationKey?: string | null
  division?: DivisionDto | null
  status: RegistrationStatus
  /** Absent for a coach or front desk, as are the contact details, gender and belt (#9107). */
  amountCents?: number | null
  /** The currency the fee was charged in. A list across competitions cannot take it from one competition (#9113). */
  currency: string
  paymentStatus?: PaymentStatus | null
  refundStatus?: RefundStatus | null
  /** Stripe took the payment but no webhook confirmed it: resolve by hand. */
  paymentUnconfirmed?: boolean
  profileMismatch?: boolean
  createdAt?: string | null
  /** The connected Stripe account it was paid into; absent for the platform's own account (spec 007 slice 6). */
  stripeAccount?: string | null
  /** The platform fee taken on the payment, in cents; 0 while the rate is 0%. */
  applicationFeeCents?: number | null
}

/** What BJJ Éire competitions have waiting for the organiser (#8003). */
export interface CompetitionAdminSummaryDto {
  /** Competitions taking sign-ups now. */
  openForSignUp: number
  /** Sign-ups in any competition not yet paid. */
  awaitingPayment: number
}
