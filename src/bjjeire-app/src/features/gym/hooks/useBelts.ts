import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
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
import {
  getBeltSystems,
  getMemberBelts,
  getMyProgress,
  getReadiness,
  getRequirements,
  recordPromotion,
  saveBeltSystem,
  saveRequirement,
} from '../api/belt-api'
import {
  BELT_MEMBER_KEY,
  BELT_PROGRESS_KEY,
  BELT_READINESS_KEY,
  BELT_REQUIREMENTS_KEY,
  BELT_SYSTEMS_KEY,
} from '../api/query-keys'

export function useBeltSystems(): UseQueryResult<BeltSystemDto[]> {
  return useQuery({
    queryKey: BELT_SYSTEMS_KEY,
    queryFn: getBeltSystems,
    retry: false,
  })
}

export function useRequirements(
  beltSystemId: string
): UseQueryResult<RankRequirementDto[]> {
  return useQuery({
    queryKey: [...BELT_REQUIREMENTS_KEY, beltSystemId],
    queryFn: () => getRequirements(beltSystemId),
    retry: false,
  })
}

export function useSaveBeltSystem(
  id: string
): UseMutationResult<BeltSystemDto, Error, SaveBeltSystemCommand> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (command: SaveBeltSystemCommand) => saveBeltSystem(id, command),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: BELT_SYSTEMS_KEY }),
  })
}

export function useSaveRequirement(): UseMutationResult<
  RankRequirementDto,
  Error,
  SaveRankRequirementCommand
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: saveRequirement,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: BELT_REQUIREMENTS_KEY }),
  })
}

/** Ready members at every location the caller reaches where belt tracking is on. */
export function useReadiness(): UseQueryResult<ReadinessDto[]> {
  return useQuery({
    queryKey: BELT_READINESS_KEY,
    queryFn: getReadiness,
    retry: false,
  })
}

export function useRecordPromotion(): UseMutationResult<
  PromotionDto,
  Error,
  RecordPromotionCommand
> {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: recordPromotion,
    // Reload after a 409 too: someone else recorded it, so the row is stale.
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: BELT_READINESS_KEY }),
  })
}

export function useMemberBelts(
  memberId: string
): UseQueryResult<MemberBeltsDto> {
  return useQuery({
    queryKey: [...BELT_MEMBER_KEY, memberId],
    queryFn: () => getMemberBelts(memberId),
    retry: false,
    enabled: memberId !== '',
  })
}

export function useMyProgress(): UseQueryResult<ProgressDto[]> {
  return useQuery({
    queryKey: BELT_PROGRESS_KEY,
    queryFn: getMyProgress,
    retry: false,
  })
}
