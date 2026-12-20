import { useEffect, useState, type JSX } from 'react'
import { Button } from '@/components/ui/button/button'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'

const copy = uiContent.memberApp.install

interface InstallChoice {
  prompt: () => Promise<void>
}

/** The browser's install offer. Absent until the phone is ready to add the app. */
export const InstallPrompt = function InstallPrompt(): JSX.Element | null {
  const [choice, setChoice] = useState<InstallChoice | null>(null)
  const [added, setAdded] = useState(false)

  useEffect((): (() => void) => {
    function onPrompt(event: Event): void {
      event.preventDefault()
      const offer = event as Event & { prompt?: () => Promise<void> }
      const prompt = offer.prompt
      if (typeof prompt === 'function') {
        setChoice({
          prompt: () => prompt.call(offer),
        })
      }
    }
    window.addEventListener('beforeinstallprompt', onPrompt)
    return () => {
      window.removeEventListener('beforeinstallprompt', onPrompt)
    }
  }, [])

  async function add(): Promise<void> {
    if (!choice) {
      return
    }
    await choice.prompt()
    setChoice(null)
    setAdded(true)
  }

  if (added) {
    return (
      <p className="text-sm text-fg-muted" role="status">
        {copy.added}
      </p>
    )
  }
  if (!choice) {
    return null
  }
  return (
    <Button
      type="button"
      variant="outline"
      data-testid={GymTestIds.MEMBER_APP_INSTALL}
      onClick={() => void add()}
    >
      {copy.add}
    </Button>
  )
}
