/**
 * What `public/member-sw.js` caches. The unit test reads that file and requires
 * these paths to appear there, so the two cannot drift (spec 010 slice S8, T142).
 * Staff and admin responses are never cached. The rotating check-in code is not
 * a member read: a cached code would be a screenshot of a dead window.
 */
export const MEMBER_SHELL = [
  '/',
  '/m',
  '/m/timetable',
  '/m/bookings',
  '/m/membership',
  '/m/progress',
  '/m/settings',
  '/manifest.webmanifest',
] as const

export const MEMBER_READS = [
  '/api/v1/timetable',
  '/api/v1/me/booking',
  '/api/v1/me/membership',
  '/api/v1/me/progress',
] as const

/** True when the path is a staff or admin URL and must not be stored. */
export function refusesCache(pathname: string): boolean {
  return pathname.includes('/admin')
}
