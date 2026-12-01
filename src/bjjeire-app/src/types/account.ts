import type { Belt, Gender } from './bjjeire-competitions'

/** A directory gym (`gymId`) or a name the holder typed (`gymId` absent). */
export interface AcademyDto {
  gymId?: string | null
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

export interface AcademyChoice {
  gymId?: string | null
  name?: string | null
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
