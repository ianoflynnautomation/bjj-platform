import { useEffect, useState, type JSX } from 'react'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { uiContent } from '@/config/ui-content'
import { useFeatureFlag } from '@/features/feature-flags'
import { KioskCheckIn } from '@/features/kiosk/components/kiosk-check-in'
import { KioskPair } from '@/features/kiosk/components/kiosk-pair'
import { getKioskToken } from '@/lib/kiosk-device'

const copy = uiContent.kiosk

/** The check-in tablet. Blank while Attendance is off (spec 010 slice S3). */
export default function KioskPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const attendance = useFeatureFlag('Attendance')
  const [token, setToken] = useState<string | null>(null)
  const [known, setKnown] = useState(false)

  useEffect((): (() => void) => {
    let cancelled = false
    void getKioskToken().then(stored => {
      if (!cancelled) {
        setToken(stored)
        setKnown(true)
      }
    })
    return (): void => {
      cancelled = true
    }
  }, [])

  if (!attendance || !known) {
    return <main />
  }
  if (token === null) {
    return (
      <main>
        <KioskPair onPaired={setToken} />
      </main>
    )
  }
  return (
    <main>
      <KioskCheckIn />
    </main>
  )
}
