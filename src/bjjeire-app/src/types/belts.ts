// Belt tracking on the wire (spec 010 slice S4). Mirrors com.bjjeire.api.belt.BeltDtos.

export type BeltSystemKind = 'adult' | 'kids' | 'custom'

export interface BeltRankDto {
  key: string
  name: string
  colour: string
  stripes: number
  order: number
}

export interface BeltSystemDto {
  id: string
  name: string
  kind: BeltSystemKind
  ranks: BeltRankDto[]
  locationIds: string[]
  version: number
}

export interface SaveBeltSystemCommand {
  name: string
  ranks: BeltRankDto[]
  locationIds: string[]
  version?: number
}

export interface RankRequirementDto {
  id: string
  beltSystemId: string
  fromRank?: string | null
  fromStripes?: number | null
  toRank: string
  toStripes: number
  minClasses?: number | null
  minWeeksAtRank?: number | null
  minAge?: number | null
  curriculumItemIds: string[]
}

export interface SaveRankRequirementCommand {
  beltSystemId: string
  toRank: string
  toStripes: number
  minClasses?: number
  minWeeksAtRank?: number
  minAge?: number
  curriculumItemIds?: string[]
}

export type RequirementKind =
  'minClasses' | 'minWeeksAtRank' | 'minAge' | 'curriculum'

export interface ReadinessCheck {
  requirement: RequirementKind
  required: number
  actual: number
  curriculumItemId?: string | null
  name?: string | null
}

export interface StepDto {
  rank: string
  rankName: string
  colour?: string | null
  stripes: number
}

export interface ReadinessDto {
  memberId: string
  memberName: string
  beltSystemId: string
  beltSystemName: string
  /** Where a promotion from this row is recorded. */
  locationId: string
  rank: string
  rankName: string
  stripes: number
  since: string
  next?: StepDto | null
  ready: boolean
  met: ReadinessCheck[]
  missing: ReadinessCheck[]
}

export interface RecordPromotionCommand {
  memberId: string
  beltSystemId: string
  toRank: string
  toStripes: number
  locationId: string
  on?: string
  supersedes?: string
}

export type PromotionSource = 'coach' | 'import'

export interface PromotionDto {
  id: string
  memberId: string
  beltSystemId: string
  fromRank?: string | null
  fromStripes?: number | null
  toRank: string
  toRankName: string
  toStripes: number
  on: string
  byStaffId?: string | null
  byName?: string | null
  locationId?: string | null
  supersedes?: string | null
  source: PromotionSource
}

export interface HeldRankDto {
  beltSystemId: string
  beltSystemName: string
  rank: string
  rankName: string
  colour?: string | null
  stripes: number
  since: string
}

export interface MemberBeltsDto {
  memberId: string
  ranks: HeldRankDto[]
  promotions: PromotionDto[]
}

export interface ProgressDto {
  beltSystemId: string
  beltSystemName: string
  rank: string
  rankName: string
  colour?: string | null
  stripes: number
  since: string
  next?: StepDto | null
  requirementsSet: boolean
  ready: boolean
  met: ReadinessCheck[]
  missing: ReadinessCheck[]
  history: PromotionDto[]
}
