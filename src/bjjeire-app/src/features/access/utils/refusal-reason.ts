import { uiContent } from '@/config/ui-content'

const reasons: Readonly<Record<string, string>> = uiContent.kiosk.reasons

/** Why a member was refused, in words. An unknown reason is shown as it came. */
export function refusalReason(reason: string): string {
  return reasons[reason] ?? reason
}
