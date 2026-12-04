import type { Belt, Gender } from './bjjeire-competitions'
import type { OrderStatus } from './orders'
import type { RegistrationStatus } from './registrations'

/** The academy the holder typed (spec 006, #9013). */
export interface AcademyDto {
  name: string
}

export interface PostalAddressDto {
  street?: string | null
  postcode?: string | null
  city?: string | null
  region?: string | null
  /** ISO 3166-1 alpha-2. */
  country?: string | null
}

/**
 * What only a competition sign-up needs (research R11). Absent until the
 * holder first gives it, at a sign-up.
 */
export interface CompetitorDetailsDto {
  middleName?: string | null
  /** ISO 3166-1 alpha-2. */
  nationality?: string | null
  /** `YYYY-MM-DD`. */
  dateOfBirth?: string | null
  gender?: Gender | null
  belt?: Belt | null
  /** Absent means "no academy". */
  academy?: AcademyDto | null
  affiliation?: string | null
  phone?: string | null
  address?: PostalAddressDto | null
}

/**
 * The signed-in holder's own BJJ Éire account (ADR-0019). Never shown to
 * anyone else. Before the first save `saved` is false and only `email` is set.
 */
export interface AccountDto {
  /** From the sign-in; not editable here. */
  email?: string | null
  /**
   * Whether the sign-in vouched for the email. Without it, guest orders do not
   * appear in the account (#7013).
   */
  emailVerified: boolean
  firstName?: string | null
  lastName?: string | null
  /** Absent until the first competition sign-up asks for it (#7004). */
  competitorDetails?: CompetitorDetailsDto | null
  /** Whether the account holds everything a competition sign-up needs. */
  profileComplete: boolean
  /** False until the holder's first save. */
  saved: boolean
}

/** A typed academy name; `null` in place of the whole choice means no academy (#9013). */
export interface AcademyChoice {
  name: string
}

export interface SaveCompetitorDetailsCommand {
  middleName?: string | null
  nationality?: string | null
  dateOfBirth: string
  gender?: Gender | null
  belt?: Belt | null
  academy?: AcademyChoice | null
  affiliation?: string | null
  phone?: string | null
  address?: PostalAddressDto | null
}

/**
 * Body of `PUT /account/me`. Without `competitorDetails` the stored ones are
 * kept, so a basic-details save never erases them.
 */
export interface SaveAccountCommand {
  firstName: string
  lastName: string
  competitorDetails?: SaveCompetitorDetailsCommand | null
}

export interface CompetitionMedalsDto {
  competitionId: string
  slug: string
  name: string
  date: string
  gold: number
  silver: number
  bronze: number
}

export interface CompetitorHistoryDto {
  gold: number
  silver: number
  bronze: number
  competitions: CompetitionMedalsDto[]
}

/** One sign-up in the organiser's account view (#7030). */
export interface AdminAccountSignUpDto {
  id?: string | null
  competitionId?: string | null
  /** Absent when the competition can no longer be found. */
  competitionName?: string | null
  /** `YYYY-MM-DD`. */
  competitionDate?: string | null
  status?: RegistrationStatus | null
}

/** One linked merch order in the organiser's account view (#7030). */
export interface AdminAccountOrderDto {
  id?: string | null
  number?: string | null
  createdAt?: string | null
  status?: OrderStatus | null
  totalCents: number
  currency?: string | null
}

/**
 * What the organiser sees of an account found by its exact email
 * (`GET /account/admin?email=`, #7030). Read-only: there is no route that
 * changes it (#7032).
 */
export interface AdminAccountDto {
  id?: string | null
  email?: string | null
  firstName?: string | null
  lastName?: string | null
  competitorDetails?: CompetitorDetailsDto | null
  createdAt?: string | null
  lastSignInAt?: string | null
  signUps?: AdminAccountSignUpDto[] | null
  orders?: AdminAccountOrderDto[] | null
}
