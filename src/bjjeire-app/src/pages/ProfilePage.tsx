import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import PageLayout from '@/components/layout/page-layout'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { AccountProfileTestIds } from '@/constants/accountDataTestIds'
import { saveOwnProfile } from '@/features/account/api/account-api'
import { OWN_PROFILE_KEY } from '@/features/account/api/query-keys'
import { AccountActions } from '@/features/account/components/account-actions'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { AccountTabs } from '@/features/account/components/account-tabs'
import { MedalHistory } from '@/features/account/components/medal-history'
import { ProfileForm } from '@/features/account/components/profile-form'
import { useOwnProfile } from '@/features/account/hooks/useOwnProfile'
import {
  emptyProfileForm,
  profileFormFrom,
} from '@/features/account/utils/profile-form'
import { accountProblemMessage } from '@/features/account/utils/problem-message'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const { profile } = uiContent.account

const Profile = function Profile(): JSX.Element {
  const queryClient = useQueryClient()
  const own = useOwnProfile()
  const competitions = useFeatureFlag('Competitions')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [savedCount, setSavedCount] = useState(0)
  const save = useMutation({
    mutationFn: saveOwnProfile,
    onSuccess: saved => {
      queryClient.setQueryData(OWN_PROFILE_KEY, saved)
      setSavedCount(count => count + 1)
      setNotice(profile.saved)
    },
    onError: failure => setError(accountProblemMessage(failure)),
  })

  if (own.isPending) {
    return <LoadingState />
  }
  if (own.isError) {
    return (
      <ErrorState
        message={profile.loadFailed}
        onRetry={() => void own.refetch()}
      />
    )
  }

  const { email } = own.data
  const existing = own.data.saved ? own.data : null
  // #7003: an account needs the names only. Competitor details are asked for at the first sign-up (#7004), and
  // edited here once they exist, while competitions are on.
  const hasCompetitorDetails = Boolean(existing?.competitorDetails)
  const fields = competitions && hasCompetitorDetails ? 'all' : 'basic'
  return (
    <div className="space-y-10" data-testid={AccountProfileTestIds.ROOT}>
      <header className="space-y-2">
        <h1 className="display-expanded text-3xl font-bold text-fg">
          {existing ? profile.heading : profile.createHeading}
        </h1>
        <p className="text-sm text-fg-subtle">{profile.intro}</p>
        {email && (
          <p
            className="text-sm text-fg-muted"
            data-testid={AccountProfileTestIds.EMAIL}
          >
            {profile.emailLabel} {email}
          </p>
        )}
        {competitions && hasCompetitorDetails && !existing?.profileComplete && (
          <p
            className="rounded-lg border border-danger-500/25 bg-danger-50 p-3 text-sm text-danger-700 dark:bg-danger-950/50 dark:text-danger-300"
            data-testid={AccountProfileTestIds.INCOMPLETE}
          >
            {profile.incomplete}
          </p>
        )}
        {competitions && existing && !hasCompetitorDetails && (
          <p
            className="text-sm text-fg-subtle"
            data-testid={AccountProfileTestIds.COMPETITOR_DETAILS_LATER}
          >
            {profile.competitorDetailsLater}
          </p>
        )}
      </header>
      {/* #9199: the title first, then where else to go. */}
      <AccountTabs />
      <ProfileForm
        // A fresh form after each save, so it shows what the API stored (trimmed).
        key={existing ? `saved-${savedCount}-${fields}` : 'new'}
        fields={fields}
        initialValues={
          existing ? profileFormFrom(existing) : emptyProfileForm()
        }
        isSaving={save.isPending}
        error={error}
        notice={notice}
        onSubmit={command => {
          setError(null)
          setNotice(null)
          save.mutate(command)
        }}
      />
      {competitions && <MedalHistory />}
      <AccountActions />
    </div>
  )
}

export default function ProfilePage(): JSX.Element {
  useDocumentTitle(uiContent.account.documentTitle)
  return (
    <PageLayout>
      <div className="space-y-6">
        <AccountSignInGate>
          <Profile />
        </AccountSignInGate>
      </div>
    </PageLayout>
  )
}
