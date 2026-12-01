import type {
  AccountDto,
  CompetitorDetailsDto,
  CompetitorHistoryDto,
  CompetitionMedalsDto,
} from '@/types/account'

export function createCompetitorDetails(
  overrides: Partial<CompetitorDetailsDto> = {}
): CompetitorDetailsDto {
  return {
    middleName: null,
    nationality: 'IE',
    dateOfBirth: '1990-04-12',
    gender: 'FEMALE',
    belt: 'BLUE',
    academy: { gymId: null, name: 'Team X' },
    affiliation: 'Alliance',
    phone: null,
    address: null,
    ...overrides,
  }
}

/** An account with complete competitor details, as a competitor has it. */
export function createAccount(overrides: Partial<AccountDto> = {}): AccountDto {
  return {
    email: 'aoife@example.test',
    emailVerified: true,
    firstName: 'Aoife',
    lastName: 'Byrne',
    competitorDetails: createCompetitorDetails(),
    profileComplete: true,
    saved: true,
    ...overrides,
  }
}

/** An account with basic details only, as a shopper has it (#7003). */
export function createBasicAccount(
  overrides: Partial<AccountDto> = {}
): AccountDto {
  return createAccount({
    competitorDetails: null,
    profileComplete: false,
    ...overrides,
  })
}

/** What the API returns before the holder's first save. */
export function createUnsavedAccount(email: string): AccountDto {
  return {
    email,
    emailVerified: true,
    firstName: null,
    lastName: null,
    competitorDetails: null,
    profileComplete: false,
    saved: false,
  }
}

export function createCompetitionMedals(
  overrides: Partial<CompetitionMedalsDto> = {}
): CompetitionMedalsDto {
  return {
    competitionId: '665624c1ad01ce465c6cf456',
    slug: 'bjjeire',
    name: 'BjjEire',
    date: '2026-06-27',
    gold: 1,
    silver: 0,
    bronze: 0,
    ...overrides,
  }
}

export function createCompetitorHistory(
  overrides: Partial<CompetitorHistoryDto> = {}
): CompetitorHistoryDto {
  return { gold: 0, silver: 0, bronze: 0, competitions: [], ...overrides }
}
