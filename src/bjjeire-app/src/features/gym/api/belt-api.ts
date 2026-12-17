import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  BeltSystemDto,
  MemberBeltsDto,
  ProgressDto,
  PromotionDto,
  RankRequirementDto,
  ReadinessDto,
  RecordPromotionCommand,
  SaveBeltSystemCommand,
  SaveRankRequirementCommand,
} from '@/types/belts'

const belts = API_RESOURCE_ROUTES.beltAdmin

/** The organisation's belt systems. The first read writes the adult and kids systems. */
export const getBeltSystems = (): Promise<BeltSystemDto[]> =>
  api.get(`${belts}/system`)

/** Replaces a system with the version read; a stale version is 409. */
export const saveBeltSystem = (
  id: string,
  command: SaveBeltSystemCommand
): Promise<BeltSystemDto> =>
  api.put(`${belts}/system/${encodeURIComponent(id)}`, command)

export const getRequirements = (
  beltSystemId: string
): Promise<RankRequirementDto[]> =>
  api.get(`${belts}/requirement`, { params: { beltSystemId } })

export const saveRequirement = (
  command: SaveRankRequirementCommand
): Promise<RankRequirementDto> => api.put(`${belts}/requirement`, command)

/** Members ready for their next stripe or belt, at every location the caller reaches. */
export const getReadiness = (): Promise<ReadinessDto[]> =>
  api.get(`${belts}/readiness`)

export const recordPromotion = (
  command: RecordPromotionCommand
): Promise<PromotionDto> => api.post(`${belts}/promotion`, command)

export const getMemberBelts = (memberId: string): Promise<MemberBeltsDto> =>
  api.get(`${belts}/member/${encodeURIComponent(memberId)}`)

/** The signed-in member's belts. Sent with the account token. */
export const getMyProgress = (): Promise<ProgressDto[]> =>
  api.get(API_RESOURCE_ROUTES.meProgress)
