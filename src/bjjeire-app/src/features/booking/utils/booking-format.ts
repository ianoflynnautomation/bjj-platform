import { isAxiosError } from 'axios'

/** The problem `type` the API refused with, such as `urn:bjjeire:session-full`. */
export function problemType(error: unknown): string | undefined {
  if (!isAxiosError(error)) {
    return undefined
  }
  const data = error.response?.data as { type?: unknown } | undefined
  return typeof data?.type === 'string' ? data.type : undefined
}

/** Whether a refusal offers the waitlist (#9240). */
export function offersWaitlist(error: unknown): boolean {
  if (!isAxiosError(error)) {
    return false
  }
  const data = error.response?.data as
    { type?: unknown; waitlist?: unknown } | undefined
  return data?.type === 'urn:bjjeire:session-full' && data.waitlist === true
}

/** Fills `{name}` placeholders in a copy string. */
export function fill(template: string, values: Record<string, string>): string {
  return template.replace(
    /\{(\w+)\}/gu,
    (whole, key: string) => values[key] ?? whole
  )
}
