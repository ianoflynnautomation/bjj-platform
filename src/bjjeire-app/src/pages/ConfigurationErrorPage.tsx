import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { ConfigurationErrorTestIds } from '@/constants/commonDataTestIds'

/** The only thing rendered when runtime configuration is present but not valid (#9142). */
export default function ConfigurationErrorPage(): JSX.Element {
  return (
    <main
      className="mx-auto max-w-xl px-4 py-16 text-center"
      data-testid={ConfigurationErrorTestIds.PAGE}
    >
      <h1
        className="text-3xl font-bold text-fg"
        data-testid={ConfigurationErrorTestIds.HEADING}
      >
        {uiContent.configurationError.title}
      </h1>
      <p className="mt-4 text-fg-muted">{uiContent.configurationError.body}</p>
    </main>
  )
}
