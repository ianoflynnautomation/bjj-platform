import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { CompetitorDetailsStepTestIds } from '@/constants/accountDataTestIds'
import { saveOwnProfile } from '../api/account-api'
import { OWN_PROFILE_KEY } from '../api/query-keys'
import { useOwnProfile } from '../hooks/useOwnProfile'
import { emptyProfileForm, profileFormFrom } from '../utils/profile-form'
import { accountProblemMessage } from '../utils/problem-message'
import { ProfileForm } from './profile-form'

const { competitorStep, profile } = uiContent.account

interface CompetitorDetailsStepProps {
  /** Called once the details are saved, so the sign-up can carry on. */
  onSaved: () => void
}

/**
 * The first competition sign-up asks for the competitor details an account
 * does not need (#7004), and returns to the sign-up once they are saved.
 */
export const CompetitorDetailsStep = function CompetitorDetailsStep({
  onSaved,
}: CompetitorDetailsStepProps): JSX.Element {
  const queryClient = useQueryClient()
  const own = useOwnProfile()
  const [error, setError] = useState<string | null>(null)
  const save = useMutation({
    mutationFn: saveOwnProfile,
    onSuccess: saved => {
      queryClient.setQueryData(OWN_PROFILE_KEY, saved)
      onSaved()
    },
    onError: failure => setError(accountProblemMessage(failure)),
  })

  let content: JSX.Element
  if (own.isPending) {
    content = <LoadingState />
  } else if (own.isError) {
    content = (
      <ErrorState
        message={profile.loadFailed}
        onRetry={() => void own.refetch()}
      />
    )
  } else {
    content = (
      <ProfileForm
        fields="all"
        submitLabel={competitorStep.submit}
        initialValues={
          own.data.saved ? profileFormFrom(own.data) : emptyProfileForm()
        }
        isSaving={save.isPending}
        error={error}
        notice={null}
        onSubmit={command => {
          setError(null)
          save.mutate(command)
        }}
      />
    )
  }

  return (
    <section
      className="space-y-6 rounded-xl bg-surface-solid p-5 ring-1 ring-hairline"
      data-testid={CompetitorDetailsStepTestIds.ROOT}
    >
      <header className="space-y-2">
        <h2 className="text-xl font-bold text-fg">{competitorStep.heading}</h2>
        <p className="text-sm text-fg-subtle">{competitorStep.intro}</p>
      </header>
      {content}
    </section>
  )
}
