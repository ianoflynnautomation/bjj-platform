import { useSyncExternalStore } from 'react'
import { currentStaff, subscribeToAdminSession } from '@/lib/staff-auth'
import type { StaffMeDto } from '@/types/staff'

/** The signed-in staff member, kept current as they sign in, refresh and sign out. */
export function useStaff(): StaffMeDto | null {
  return useSyncExternalStore(subscribeToAdminSession, currentStaff)
}
