import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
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

const admin = API_RESOURCE_ROUTES.bookingAdmin
const me = API_RESOURCE_ROUTES.meBooking
const trial = API_RESOURCE_ROUTES.trial

/** Sessions open to booking at one location this week. Public: members and visitors read the same list. */
export const getBookableSessions = (
  locationId: string
): Promise<TrialSessionDto[]> => api.get(trial, { params: { locationId } })

export const bookTrial = (command: TrialCommand): Promise<TrialResultDto> =>
  api.post(trial, command)

export const getMyBookings = (): Promise<BookingDto[]> => api.get(me)

export const book = (command: BookCommand): Promise<BookingDto> =>
  api.post(me, command)

export const cancelMyBooking = (bookingId: string): Promise<BookingDto> =>
  api.delete(`${me}/${encodeURIComponent(bookingId)}`)

export const getMemberRules = (locationId: string): Promise<BookingRulesDto> =>
  api.get(`${me}/rules/${encodeURIComponent(locationId)}`)

export const getOpenSlots = (locationId: string): Promise<PrivateSlotDto[]> =>
  api.get(`${me}/private-slot`, { params: { locationId } })

export const bookPrivateSlot = (slotId: string): Promise<BookingDto> =>
  api.post(`${me}/private-slot/${encodeURIComponent(slotId)}`, {})

export const getClassList = (sessionId: string): Promise<BookingDto[]> =>
  api.get(`${admin}/session/${encodeURIComponent(sessionId)}`)

export const cancelBookingForMember = (
  bookingId: string
): Promise<BookingDto> =>
  api.post(`${admin}/${encodeURIComponent(bookingId)}/cancel`, {})

export const getBookingRules = (locationId: string): Promise<BookingRulesDto> =>
  api.get(`${admin}/rules/${encodeURIComponent(locationId)}`)

export const saveBookingRules = (
  locationId: string,
  command: SaveBookingRulesCommand
): Promise<BookingRulesDto> =>
  api.put(`${admin}/rules/${encodeURIComponent(locationId)}`, command)

export const getPrivateSlots = (
  locationId: string
): Promise<PrivateSlotDto[]> =>
  api.get(`${admin}/private-slot`, { params: { locationId } })

export const createPrivateSlot = (
  command: SavePrivateSlotCommand
): Promise<PrivateSlotDto> => api.post(`${admin}/private-slot`, command)

export const deletePrivateSlot = (slotId: string): Promise<void> =>
  api.delete(`${admin}/private-slot/${encodeURIComponent(slotId)}`)
