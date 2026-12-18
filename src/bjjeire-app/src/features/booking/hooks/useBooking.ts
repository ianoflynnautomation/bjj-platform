import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import { featureLocationsQueryOptions } from '@/features/feature-flags'
import type {
  BookCommand,
  BookingDto,
  BookingRulesDto,
  PrivateSlotDto,
  SaveBookingRulesCommand,
  SavePrivateSlotCommand,
  TrialCommand,
  TrialResultDto,
  TrialSessionDto,
} from '@/types/booking'
import {
  book,
  bookPrivateSlot,
  bookTrial,
  cancelBookingForMember,
  cancelMyBooking,
  createPrivateSlot,
  deletePrivateSlot,
  getBookableSessions,
  getBookingRules,
  getClassList,
  getMemberRules,
  getMyBookings,
  getOpenSlots,
  getPrivateSlots,
  saveBookingRules,
} from '../api/booking-api'
import {
  BOOKABLE_SESSIONS_KEY,
  BOOKING_RULES_KEY,
  CLASS_LIST_KEY,
  MEMBER_RULES_KEY,
  MY_BOOKINGS_KEY,
  OPEN_SLOTS_KEY,
  PRIVATE_SLOTS_KEY,
} from '../api/query-keys'

/** Locations where Booking is on, sorted. Empty until the switches load. */
export function useBookingLocations(): { ids: string[]; isPending: boolean } {
  const locations = useQuery(featureLocationsQueryOptions())
  const ids = Object.entries(locations.data ?? {})
    .filter(([, flags]) => flags.Booking === true)
    .map(([id]) => id)
    .sort()
  return { ids, isPending: locations.isPending }
}

/** This week's bookable sessions at every given location, soonest first. */
export function useBookableSessions(
  locationIds: string[]
): UseQueryResult<TrialSessionDto[]> {
  return useQuery({
    queryKey: [...BOOKABLE_SESSIONS_KEY, ...locationIds],
    queryFn: () =>
      Promise.all(locationIds.map(id => getBookableSessions(id))).then(lists =>
        lists.flat().sort((a, b) => a.startsAt.localeCompare(b.startsAt))
      ),
    enabled: locationIds.length > 0,
    retry: false,
  })
}

export function useMyBookings(): UseQueryResult<BookingDto[]> {
  return useQuery({
    queryKey: MY_BOOKINGS_KEY,
    queryFn: getMyBookings,
    retry: false,
  })
}

/** Each location's cancellation rule, keyed by location id. */
export function useMemberRules(
  locationIds: string[]
): UseQueryResult<Record<string, BookingRulesDto>> {
  return useQuery({
    queryKey: [...MEMBER_RULES_KEY, ...locationIds],
    queryFn: () =>
      Promise.all(locationIds.map(id => getMemberRules(id))).then(rules =>
        Object.fromEntries(rules.map(rule => [rule.locationId, rule]))
      ),
    enabled: locationIds.length > 0,
    retry: false,
  })
}

export function useOpenSlots(
  locationIds: string[]
): UseQueryResult<PrivateSlotDto[]> {
  return useQuery({
    queryKey: [...OPEN_SLOTS_KEY, ...locationIds],
    queryFn: () =>
      Promise.all(locationIds.map(id => getOpenSlots(id))).then(lists =>
        lists.flat().sort((a, b) => a.startsAt.localeCompare(b.startsAt))
      ),
    enabled: locationIds.length > 0,
    retry: false,
  })
}

function useInvalidateMine(): () => Promise<void> {
  const client = useQueryClient()
  return async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: MY_BOOKINGS_KEY }),
      client.invalidateQueries({ queryKey: BOOKABLE_SESSIONS_KEY }),
      client.invalidateQueries({ queryKey: OPEN_SLOTS_KEY }),
    ])
  }
}

export function useBook(): UseMutationResult<BookingDto, Error, BookCommand> {
  const invalidate = useInvalidateMine()
  return useMutation({ mutationFn: book, onSuccess: invalidate })
}

export function useCancelMyBooking(): UseMutationResult<
  BookingDto,
  Error,
  string
> {
  const invalidate = useInvalidateMine()
  return useMutation({ mutationFn: cancelMyBooking, onSuccess: invalidate })
}

export function useBookPrivateSlot(): UseMutationResult<
  BookingDto,
  Error,
  string
> {
  const invalidate = useInvalidateMine()
  return useMutation({ mutationFn: bookPrivateSlot, onSuccess: invalidate })
}

export function useBookTrial(): UseMutationResult<
  TrialResultDto,
  Error,
  TrialCommand
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: bookTrial,
    onSuccess: () =>
      client.invalidateQueries({ queryKey: BOOKABLE_SESSIONS_KEY }),
  })
}

export function useClassList(
  sessionId: string | null
): UseQueryResult<BookingDto[]> {
  return useQuery({
    queryKey: [...CLASS_LIST_KEY, sessionId],
    queryFn: () => getClassList(sessionId ?? ''),
    enabled: sessionId !== null,
    retry: false,
  })
}

export function useCancelForMember(
  sessionId: string | null
): UseMutationResult<BookingDto, Error, string> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: cancelBookingForMember,
    onSuccess: () =>
      client.invalidateQueries({ queryKey: [...CLASS_LIST_KEY, sessionId] }),
  })
}

export function useBookingRules(
  locationId: string | null
): UseQueryResult<BookingRulesDto> {
  return useQuery({
    queryKey: [...BOOKING_RULES_KEY, locationId],
    queryFn: () => getBookingRules(locationId ?? ''),
    enabled: locationId !== null,
    retry: false,
  })
}

export function useSaveBookingRules(
  locationId: string | null
): UseMutationResult<BookingRulesDto, Error, SaveBookingRulesCommand> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: command => saveBookingRules(locationId ?? '', command),
    onSuccess: saved =>
      client.setQueryData([...BOOKING_RULES_KEY, locationId], saved),
  })
}

export function usePrivateSlots(
  locationId: string | null
): UseQueryResult<PrivateSlotDto[]> {
  return useQuery({
    queryKey: [...PRIVATE_SLOTS_KEY, locationId],
    queryFn: () => getPrivateSlots(locationId ?? ''),
    enabled: locationId !== null,
    retry: false,
  })
}

export function useCreatePrivateSlot(): UseMutationResult<
  PrivateSlotDto,
  Error,
  SavePrivateSlotCommand
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: createPrivateSlot,
    onSuccess: () => client.invalidateQueries({ queryKey: PRIVATE_SLOTS_KEY }),
  })
}

export function useDeletePrivateSlot(): UseMutationResult<void, Error, string> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: deletePrivateSlot,
    onSuccess: () => client.invalidateQueries({ queryKey: PRIVATE_SLOTS_KEY }),
  })
}
