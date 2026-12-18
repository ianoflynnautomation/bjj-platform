import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  createBookableSession,
  createBookingRules,
} from '@/testing/factories/booking.factory'
import type {
  BookingDto,
  PrivateSlotDto,
  TrialSessionDto,
} from '@/types/booking'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

export const LOCATION_FLAGS_API = testApiUrl(API_ROUTES.featureFlagsLocations)
export const TRIAL_API = testApiUrl(API_ROUTES.trial)
export const ME_BOOKING_API = testApiUrl(API_ROUTES.meBooking)
export const BOOKING_ADMIN_API = testApiUrl(API_ROUTES.bookingAdmin)

/** Booking is on at the bootstrap location, with this week's sessions. */
export function seedBookingOn(
  sessions: TrialSessionDto[] = [createBookableSession()]
): void {
  server.use(
    http.get(LOCATION_FLAGS_API, () =>
      HttpResponse.json({
        [BOOTSTRAP_LOCATION_ID]: { Gym: true, Booking: true },
      })
    ),
    http.get(TRIAL_API, () => HttpResponse.json(sessions))
  )
}

/** The signed-in member's bookings, rules and open private-lesson times. */
export function seedMemberBookings(
  bookings: BookingDto[] = [],
  slots: PrivateSlotDto[] = []
): void {
  server.use(
    http.get(ME_BOOKING_API, () => HttpResponse.json(bookings)),
    http.get(`${ME_BOOKING_API}/rules/:locationId`, () =>
      HttpResponse.json(createBookingRules())
    ),
    http.get(`${ME_BOOKING_API}/private-slot`, () => HttpResponse.json(slots))
  )
}
