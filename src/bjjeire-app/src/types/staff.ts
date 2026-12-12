// Staff logins, sessions and support access (spec 007 slice 5, ADR-0024).
// Hand-written; the generated OpenAPI types are rebuilt in CI.

export type StaffRole = 'OWNER' | 'MANAGER' | 'COACH' | 'FRONT_DESK'

export type StaffLoginState = 'INVITED' | 'ACTIVE' | 'REMOVED'

export interface StaffPasskeyDto {
  id: string
  label: string
  createdAt: string
  lastUsedAt?: string | null
}

/** Who is signed in. `locationIds` is empty for an owner and for support access (every location). */
export interface StaffMeDto {
  id: string
  email: string
  displayName: string
  role: StaffRole
  locationIds: string[]
  support: boolean
  supportEndsAt?: string | null
  passkeys: StaffPasskeyDto[]
}

export interface StaffSessionDto {
  accessToken: string
  expiresAt: string
  staff: StaffMeDto
}

/** WebAuthn options in their JSON form, for `navigator.credentials`. */
export interface PasskeyOptionsDto {
  ceremonyId: string
  publicKey: Record<string, unknown>
}

export interface StaffLoginDto {
  id: string
  email: string
  displayName: string
  role: StaffRole
  locationIds: string[]
  state: StaffLoginState
  passkeys: StaffPasskeyDto[]
  createdAt: string
  version: number
}

export interface InviteStaffCommand {
  email: string
  displayName: string
  role: StaffRole
  locationIds: string[]
}

export interface UpdateStaffCommand {
  displayName: string
  role: StaffRole
  locationIds: string[]
  version: number
}

export interface SupportGrantDto {
  id: string
  operatorEmail: string
  reason: string
  grantedBy: string
  startsAt: string
  endsAt: string
  endedAt?: string | null
  live: boolean
}

export interface CreateSupportGrantCommand {
  operatorEmail: string
  reason: string
  hours: number
}

export interface SupportActionDto {
  at: string
  action: string
  entityType: string
  entityId?: string | null
}
