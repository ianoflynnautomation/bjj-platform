import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'
import type {
  StaffLoginDto,
  StaffMeDto,
  StaffRole,
  StaffSessionDto,
  SupportGrantDto,
} from '@/types/staff'

/** The bearer token every signed-in staff test sends. */
export const STAFF_TOKEN = 'staff-token'

const IDS: Record<StaffRole, string> = {
  OWNER: '5af000000000000000000001',
  MANAGER: '5af000000000000000000002',
  COACH: '5af000000000000000000003',
  FRONT_DESK: '5af000000000000000000004',
}

export function createStaffMe(
  role: StaffRole = 'OWNER',
  overrides: Partial<StaffMeDto> = {}
): StaffMeDto {
  return {
    id: IDS[role],
    email: `${role.toLowerCase().replace('_', '-')}@bjjeire.test`,
    displayName: `Test ${role.toLowerCase().replace('_', ' ')}`,
    role,
    locationIds: role === 'OWNER' ? [] : [BOOTSTRAP_LOCATION_ID],
    support: false,
    supportEndsAt: null,
    passkeys: [
      {
        id: 'passkey-1',
        label: 'Laptop',
        createdAt: '2026-05-01T09:00:00Z',
        lastUsedAt: null,
      },
    ],
    ...overrides,
  }
}

export function createStaffSession(
  role: StaffRole = 'OWNER',
  overrides: Partial<StaffMeDto> = {}
): StaffSessionDto {
  return {
    accessToken: STAFF_TOKEN,
    // Far ahead, so no test refreshes mid-way.
    expiresAt: '2099-01-01T00:00:00Z',
    staff: createStaffMe(role, overrides),
  }
}

export function createStaffLogin(
  overrides: Partial<StaffLoginDto> = {}
): StaffLoginDto {
  return {
    id: '5af0000000000000000000aa',
    email: 'coach@bjjeire.test',
    displayName: 'Aoife Coach',
    role: 'COACH',
    locationIds: [BOOTSTRAP_LOCATION_ID],
    state: 'ACTIVE',
    passkeys: [],
    createdAt: '2026-05-01T09:00:00Z',
    version: 0,
    ...overrides,
  }
}

export function createSupportGrant(
  overrides: Partial<SupportGrantDto> = {}
): SupportGrantDto {
  return {
    id: '5af0000000000000000000cc',
    operatorEmail: 'operator@platform.test',
    reason: 'Stripe setup',
    grantedBy: IDS.OWNER,
    startsAt: '2026-05-31T09:00:00Z',
    endsAt: '2026-05-31T11:00:00Z',
    endedAt: null,
    live: true,
    ...overrides,
  }
}
