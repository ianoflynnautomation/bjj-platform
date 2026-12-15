import { useEffect, useState } from 'react'
import {
  loadKioskRules,
  readQueue,
  removeQueued,
  saveKioskRules,
} from '@/lib/kiosk-device'
import type { KioskTodayDto } from '@/types/kiosk'
import { getKioskToday, syncCheckIns } from '../api/kiosk-api'

const REFRESH_MS = 5 * 60 * 1000

export interface KioskDesk {
  rules: KioskTodayDto | null
  online: boolean
  failed: boolean
  reload: () => void
}

/** Today's cached rules, the offline banner, and the sync when the tablet reconnects. */
export function useKioskDesk(active: boolean): KioskDesk {
  const [online, setOnline] = useState(navigator.onLine)
  const [rules, setRules] = useState<KioskTodayDto | null>(null)
  const [failed, setFailed] = useState(false)
  const [reloadToken, setReloadToken] = useState(0)

  useEffect((): (() => void) => {
    function cameOnline(): void {
      setOnline(true)
    }
    function wentOffline(): void {
      setOnline(false)
    }
    window.addEventListener('online', cameOnline)
    window.addEventListener('offline', wentOffline)
    return (): void => {
      window.removeEventListener('online', cameOnline)
      window.removeEventListener('offline', wentOffline)
    }
  }, [])

  useEffect((): (() => void) => {
    if (!active) {
      return (): void => undefined
    }
    let cancelled = false
    void loadKioskRules().then(cached => {
      if (!cancelled && isToday(cached)) {
        setRules(cached)
      }
    })
    return (): void => {
      cancelled = true
    }
  }, [active])

  useEffect((): (() => void) => {
    if (!active || !online) {
      return (): void => undefined
    }
    let cancelled = false
    async function refresh(): Promise<void> {
      try {
        const today = await getKioskToday()
        if (cancelled) {
          return
        }
        setRules(today)
        setFailed(false)
        await saveKioskRules(today)
      } catch {
        if (cancelled) {
          return
        }
        const cached = await loadKioskRules()
        if (isToday(cached)) {
          setRules(cached)
        } else {
          setFailed(true)
        }
      }
    }
    void refresh()
    const timer = window.setInterval(() => {
      void refresh()
    }, REFRESH_MS)
    return (): void => {
      cancelled = true
      window.clearInterval(timer)
    }
  }, [active, online, reloadToken])

  useEffect((): (() => void) => {
    if (!active || !online) {
      return (): void => undefined
    }
    let cancelled = false
    void (async (): Promise<void> => {
      const queued = await readQueue()
      if (cancelled || queued.length === 0) {
        return
      }
      await syncCheckIns(queued)
      if (!cancelled) {
        await removeQueued(queued.map(item => item.opId))
      }
    })()
    return (): void => {
      cancelled = true
    }
  }, [active, online])

  return {
    rules,
    online,
    failed,
    reload: () => setReloadToken(value => value + 1),
  }
}

function isToday(value: unknown): value is KioskTodayDto {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  return Array.isArray((value as KioskTodayDto).codes)
}
