import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useOrganisations } from '../hooks/use-member-app'

const copy = uiContent.memberApp.organisations

/** Other organisations open in their own app. This tenant is marked current (#9271). */
export const OrganisationSwitcher =
  function OrganisationSwitcher(): JSX.Element {
    const organisations = useOrganisations()

    if (organisations.isPending) {
      return <LoadingState />
    }
    if (organisations.isError) {
      return (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void organisations.refetch()}
        />
      )
    }
    return (
      <section
        className="space-y-3 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
        aria-labelledby="member-app-organisations"
        data-testid={GymTestIds.MEMBER_APP_ORGANISATIONS}
      >
        <h2
          id="member-app-organisations"
          className="text-lg font-semibold text-fg"
        >
          {copy.heading}
        </h2>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
        <ul className="space-y-2">
          {organisations.data.organisations.map(choice => (
            <li key={choice.id}>
              {choice.current ? (
                <p className="text-sm font-medium text-fg">
                  {copy.current(choice.name)}
                </p>
              ) : (
                <a
                  href={choice.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-sm font-semibold text-accent underline-offset-2 hover:underline"
                >
                  {copy.open(choice.name)}
                </a>
              )}
            </li>
          ))}
        </ul>
      </section>
    )
  }
