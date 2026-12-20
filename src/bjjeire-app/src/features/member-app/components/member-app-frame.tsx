import { useEffect, type JSX, type ReactNode } from 'react'
import { useFeatureFlag } from '@/features/feature-flags'
import { InstallPrompt } from './install-prompt'
import { MemberAppNav } from './member-app-nav'

interface MemberAppFrameProps {
  children: ReactNode
}

/** Phone navigation and the service worker, only while Member app is on. */
export const MemberAppFrame = function MemberAppFrame({
  children,
}: MemberAppFrameProps): JSX.Element {
  const on = useFeatureFlag('MemberApp')

  useEffect((): (() => void) => {
    if (!on || !('serviceWorker' in navigator)) {
      return () => undefined
    }
    void navigator.serviceWorker
      .register('/member-sw.js')
      .catch(() => undefined)
    return () => undefined
  }, [on])

  if (!on) {
    return <>{children}</>
  }
  return (
    <div className="space-y-6">
      <MemberAppNav />
      <InstallPrompt />
      {children}
    </div>
  )
}
