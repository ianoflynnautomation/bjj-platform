import type {
  AccountDto,
  AdminAccountDto,
  AdminAccountOrderDto,
  AdminAccountSignUpDto,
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

/** A sign-up as the organiser's account view lists it (#7030). */
export function createAdminAccountSignUp(
  overrides: Partial<AdminAccountSignUpDto> = {}
): AdminAccountSignUpDto {
  return {
    id: '665624c1ad01ce465c6cf500',
    competitionId: '665624c1ad01ce465c6cf490',
    competitionName: 'Summer Open',
    competitionDate: '2026-06-27',
    status: 'CONFIRMED',
    ...overrides,
  }
}

/** A linked order as the organiser's account view lists it (#7030). */
export function createAdminAccountOrder(
  overrides: Partial<AdminAccountOrderDto> = {}
): AdminAccountOrderDto {
  return {
    id: '665624c1ad01ce465c6cf510',
    number: 'BJE-20260530-0001',
    createdAt: '2026-05-30T10:00:00Z',
    status: 'DISPATCHED',
    totalCents: 4500,
    currency: 'EUR',
    ...overrides,
  }
}

/** An account as the organiser finds it by email (#7030). */
export function createAdminAccount(
  overrides: Partial<AdminAccountDto> = {}
): AdminAccountDto {
  return {
    id: '665624c1ad01ce465c6cf4aa',
    email: 'aoife@example.test',
    firstName: 'Aoife',
    lastName: 'Byrne',
    competitorDetails: createCompetitorDetails(),
    createdAt: '2026-01-10T09:00:00Z',
    lastSignInAt: '2026-05-30T09:00:00Z',
    signUps: [createAdminAccountSignUp()],
    orders: [createAdminAccountOrder()],
    ...overrides,
  }
}

export function createCompetitorHistory(
  overrides: Partial<CompetitorHistoryDto> = {}
): CompetitorHistoryDto {
  return { gold: 0, silver: 0, bronze: 0, competitions: [], ...overrides }
}
