import type { JSX } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { SignUpPageTestIds } from '@/constants/registrationDataTestIds'
import { AccountSignInGate } from '@/features/account/components/account-sign-in-gate'
import { CompetitorDetailsStep } from '@/features/account/components/competitor-details-step'
import { createRegistration } from '@/features/registrations/api/registration-api'
import { AbandonedCheckout } from '@/features/registrations/components/abandoned-checkout'
import { SignUpForm } from '@/features/registrations/components/sign-up-form'
import { useCheckoutRedirect } from '@/features/registrations/hooks/useCheckoutRedirect'
import { useEligibleDivisions } from '@/features/registrations/hooks/useEligibleDivisions'
import { registrationProblemType } from '@/features/registrations/utils/registration-problem'
import { useCompetition } from '@/features/competitions/hooks/useCompetition'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import type { CompetitionDto } from '@/types/competitions'

const { signUp, problems } = uiContent.registrations

const noticeClass =
  'rounded-xl bg-surface-solid p-5 text-sm text-fg ring-1 ring-hairline'

interface ChooseDivisionProps {
  competition: CompetitionDto
}

const ChooseDivision = function ChooseDivision({
  competition,
}: ChooseDivisionProps): JSX.Element {
  const open = competition.registrationState === 'OPEN'
  const eligible = useEligibleDivisions(competition.id, open)
  const start = useCheckoutRedirect(createRegistration)

  if (!open) {
    return (
      <p className={noticeClass} data-testid={SignUpPageTestIds.NOT_OPEN}>
        {competition.registrationState === 'FULL'
          ? problems['urn:bjjeire:competition-full']
          : signUp.notOpen}
      </p>
    )
  }
  if (eligible.isPending) {
    return <LoadingState />
  }
  if (eligible.isError) {
    const type = registrationProblemType(eligible.error)
    if (type === 'urn:bjjeire:profile-incomplete') {
      // #7004: ask for the competitor details here, then offer the divisions.
      return <CompetitorDetailsStep onSaved={() => void eligible.refetch()} />
    }
    if (type === 'urn:bjjeire:under-18') {
      return (
        <p className={noticeClass} data-testid={SignUpPageTestIds.UNDER_18}>
          {signUp.underEighteen}
        </p>
      )
    }
    if (type === 'urn:bjjeire:registration-not-open') {
      return (
        <p className={noticeClass} data-testid={SignUpPageTestIds.NOT_OPEN}>
          {signUp.notOpen}
        </p>
      )
    }
    return (
      <ErrorState
        message={signUp.loadFailed}
        onRetry={() => void eligible.refetch()}
      />
    )
  }
  if (eligible.data.length === 0) {
    return (
      <p className={noticeClass} data-testid={SignUpPageTestIds.NO_DIVISIONS}>
        {signUp.noDivisions}
      </p>
    )
  }
  return (
    <SignUpForm
      competition={competition}
      divisions={eligible.data}
      isSubmitting={start.isPending}
      error={start.error}
      onSubmit={divisionId =>
        start.start({
          competitionId: competition.id,
          divisionId,
          acceptPublicListing: true,
          acceptTerms: true,
        })
      }
    />
  )
}

/** `/competitions/:slug/signup`: choose a division, consent, and go to Checkout (User Story 3). */
export default function SignUpPage(): JSX.Element {
  useDocumentTitle(signUp.documentTitle)
  const { slug = '' } = useParams()
  const [searchParams] = useSearchParams()
  const returnedRegistration = searchParams.get('registration')
  const { competition, isLoading, formattedErrorMessage, refetch } =
    useCompetition(slug)

  let content: JSX.Element
  if (competition) {
    content = (
      <div className="space-y-6">
        <Link
          to={paths.competition.getHref(competition.slug)}
          className="inline-block text-sm font-semibold text-primary-700 underline-offset-2 hover:underline dark:text-primary-300"
          data-testid={SignUpPageTestIds.BACK_LINK}
        >
          {`← ${signUp.backLink}`}
        </Link>
        <h1
          className="display-expanded text-3xl font-bold text-fg"
          data-testid={SignUpPageTestIds.HEADING}
        >
          {`${signUp.headingPrefix} ${competition.name}`}
        </h1>
        <AccountSignInGate>
          <div className="space-y-6">
            {returnedRegistration && (
              <AbandonedCheckout registrationId={returnedRegistration} />
            )}
            <ChooseDivision competition={competition} />
          </div>
        </AccountSignInGate>
      </div>
    )
  } else if (isLoading) {
    content = <LoadingState />
  } else {
    content = (
      <ErrorState
        message={formattedErrorMessage}
        onRetry={() => void refetch()}
      />
    )
  }

  return (
    <PageLayout>
      <div className="mx-auto max-w-3xl" data-testid={SignUpPageTestIds.ROOT}>
        {content}
      </div>
    </PageLayout>
  )
}
