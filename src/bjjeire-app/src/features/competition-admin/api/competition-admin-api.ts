import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type { PaginatedResponse } from '@/types/common'
import type {
  AdminCancelCommand,
  AdminRegistrationDto,
  CompetitionAdminSummaryDto,
  CancellationDto,
  ChangeDivisionCommand,
  MergeTeamsCommand,
  TeamMergeDto,
} from '@/types/registrations'
import type {
  AdminDivisionResultDto,
  CompetitionCommand,
  CompetitionDto,
  CompetitionSummaryDto,
  RecordResultCommand,
  UpdateCompetitionCommand,
} from '@/types/competitions'

const { competitions, competitionsAdmin } = API_RESOURCE_ROUTES

/** The API's largest page: the organiser sees every competition at once. */
const ADMIN_PAGE_SIZE = 100

/**
 * Every competition, or with `openForSignUp` only those taking sign-ups now
 * (#8003).
 */
export const getAdminCompetitions = (
  openForSignUp = false
): Promise<PaginatedResponse<CompetitionSummaryDto>> =>
  api.get(competitionsAdmin, {
    params: {
      page: 1,
      pageSize: ADMIN_PAGE_SIZE,
      ...(openForSignUp ? { openForSignUp: true } : {}),
    },
  })

/** What BJJ Éire competitions have waiting for the organiser, for the admin overview (#8003). */
export const getCompetitionAdminSummary =
  (): Promise<CompetitionAdminSummaryDto> =>
    api.get(`${competitionsAdmin}/summary`)

/** Sign-ups awaiting payment across every competition, oldest first (#8003). */
export const getSignUpsAwaitingPayment = (
  page: number
): Promise<PaginatedResponse<AdminRegistrationDto>> =>
  api.get(`${competitionsAdmin}/registration`, {
    params: { status: 'AWAITING_PAYMENT', page, pageSize: ADMIN_PAGE_SIZE },
  })

export const getAdminCompetition = (id: string): Promise<CompetitionDto> =>
  api.get(`${competitionsAdmin}/${encodeURIComponent(id)}`)

export const createCompetition = (
  command: CompetitionCommand
): Promise<CompetitionDto> => api.post(competitions, command)

export const updateCompetition = (
  id: string,
  command: UpdateCompetitionCommand
): Promise<CompetitionDto> =>
  api.put(`${competitions}/${encodeURIComponent(id)}`, command)

export const publishCompetition = (id: string): Promise<CompetitionDto> =>
  api.post(`${competitions}/${encodeURIComponent(id)}/publish`)

const competitionPath = (id: string): string =>
  `${competitions}/${encodeURIComponent(id)}`

/** Refunds every confirmed sign-up and mails each competitor (#5026). Safe to repeat. */
export const cancelCompetition = (id: string): Promise<CompetitionDto> =>
  api.post(`${competitionPath(id)}/cancel`)

export const getCompetitionRegistrations = (
  id: string,
  page: number
): Promise<PaginatedResponse<AdminRegistrationDto>> =>
  api.get(`${competitionPath(id)}/registration`, {
    params: { page, pageSize: ADMIN_PAGE_SIZE },
  })

/** Every sign-up as CSV text, for a download built in the browser (the request needs the token). */
export const exportCompetitionRegistrations = (id: string): Promise<string> =>
  api.get(`${competitionPath(id)}/registration`, {
    params: { format: 'csv' },
    responseType: 'text',
  })

export const moveCompetitionRegistration = (
  id: string,
  registrationId: string,
  command: ChangeDivisionCommand
): Promise<AdminRegistrationDto> =>
  api.put(
    `${competitionPath(id)}/registration/${encodeURIComponent(registrationId)}/division`,
    command
  )

export const cancelCompetitionRegistration = (
  id: string,
  registrationId: string,
  command: AdminCancelCommand
): Promise<CancellationDto> =>
  api.post(
    `${competitionPath(id)}/registration/${encodeURIComponent(registrationId)}/cancel`,
    command
  )

export const mergeCompetitionTeams = (
  id: string,
  command: MergeTeamsCommand
): Promise<TeamMergeDto> =>
  api.post(`${competitionPath(id)}/team-merge`, command)

/** Each division's recorded podium and its confirmed competitors, for the results tab. */
export const getCompetitionResults = (
  id: string
): Promise<AdminDivisionResultDto[]> =>
  api.get(`${competitionsAdmin}/${encodeURIComponent(id)}/result`)

const resultPath = (id: string, divisionId: string): string =>
  `${competitionPath(id)}/division/${encodeURIComponent(divisionId)}/result`

/** Records or replaces a division's podium (FR-031). */
export const recordDivisionResult = (
  id: string,
  divisionId: string,
  command: RecordResultCommand
): Promise<AdminDivisionResultDto> =>
  api.put(resultPath(id, divisionId), command)

export const clearDivisionResult = (
  id: string,
  divisionId: string
): Promise<void> => api.delete(resultPath(id, divisionId))

/** Names the winners on the leaderboard (FR-040). Results can still be corrected. */
export const finishCompetition = (id: string): Promise<CompetitionDto> =>
  api.post(`${competitionPath(id)}/finish`)
