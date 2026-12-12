import { isAxiosError } from 'axios'
import { uiContent } from '@/config/ui-content'

const { errors } = uiContent.staff.admin

/** The API's own explanation of a refused change, such as the last owner (#9104), written for the owner to act on. */
export function problemMessage(error: unknown): string {
  if (!isAxiosError(error)) {
    return errors.generic
  }
  if (error.response?.status === 401) {
    return errors.signedOut
  }
  const detail: unknown = (
    error.response?.data as { detail?: unknown } | undefined
  )?.detail
  return typeof detail === 'string' && detail !== '' ? detail : errors.generic
}
