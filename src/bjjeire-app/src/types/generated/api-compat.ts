import type { components } from './api'
import type {
  DivisionDto,
  CompetitionCommand,
  CompetitionDto,
  CompetitionSummaryDto,
  UpdateCompetitionCommand,
} from '@/types/competitions'

type ApiCompetitionDto = components['schemas']['CompetitionDto']
type ApiCompetitionSummaryDto = components['schemas']['CompetitionSummaryDto']
type ApiDivisionDto = components['schemas']['DivisionDto']
type ApiCreateCompetition = components['schemas']['CreateCompetitionCommand']
type ApiUpdateCompetition = components['schemas']['UpdateCompetitionCommand']

// A property typed `never` is assignable to `true`, so a mapped `true | never`
// check stays green when the SPA invents a field. Exclude is the check that fails.
type KeysArePublished<Frontend, Api> =
  Exclude<keyof Frontend, keyof Api> extends never ? true : never

type _CompetitionKeyCheck = KeysArePublished<CompetitionDto, ApiCompetitionDto>
type _CompetitionSummaryKeyCheck = KeysArePublished<
  CompetitionSummaryDto,
  ApiCompetitionSummaryDto
>
type _DivisionKeyCheck = KeysArePublished<DivisionDto, ApiDivisionDto>
type _CreateCompetitionKeyCheck = KeysArePublished<
  CompetitionCommand,
  ApiCreateCompetition
>
type _UpdateCompetitionKeyCheck = KeysArePublished<
  UpdateCompetitionCommand,
  ApiUpdateCompetition
>
// The enum wire values the SPA switches on must be the ones the API serves.
type _RegistrationStateMatches =
  CompetitionDto['registrationState'] extends NonNullable<
    ApiCompetitionDto['registrationState']
  >
    ? true
    : never
type _CompetitionStatusMatches =
  CompetitionDto['status'] extends NonNullable<ApiCompetitionDto['status']>
    ? true
    : never
type _DivisionValuesMatch = [
  DivisionDto['discipline'],
  DivisionDto['gender'],
  DivisionDto['ageCategory'],
  DivisionDto['belt'],
] extends [
  ApiDivisionDto['discipline'],
  ApiDivisionDto['gender'],
  ApiDivisionDto['ageCategory'],
  ApiDivisionDto['belt'],
]
  ? true
  : never
type _PageUrlAllowsNull =
  null extends components['schemas']['PaginationMetadata']['nextPageUrl']
    ? null extends components['schemas']['PaginationMetadata']['previousPageUrl']
      ? true
      : never
    : never

const _competitionOk: _CompetitionKeyCheck = true
const _competitionSummaryOk: _CompetitionSummaryKeyCheck = true
const _divisionOk: _DivisionKeyCheck = true
const _createCompetitionOk: _CreateCompetitionKeyCheck = true
const _updateCompetitionOk: _UpdateCompetitionKeyCheck = true
const _registrationStateOk: _RegistrationStateMatches = true
const _competitionStatusOk: _CompetitionStatusMatches = true
const _divisionValuesOk: _DivisionValuesMatch = true
const _pageUrlsOk: _PageUrlAllowsNull = true

export {
  _competitionOk,
  _competitionSummaryOk,
  _divisionOk,
  _createCompetitionOk,
  _updateCompetitionOk,
  _registrationStateOk,
  _competitionStatusOk,
  _divisionValuesOk,
  _pageUrlsOk,
}
