import { isAxiosError } from 'axios'

/** Whether the API refused because the record is at a location this staff member does not work at (#9102). */
export function refusedForLocation(error: unknown): boolean {
  return (
    isAxiosError<{ reason?: string } | undefined>(error) &&
    error.response?.status === 403 &&
    error.response.data?.reason === 'location'
  )
}
