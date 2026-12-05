import type { JSX, ReactNode } from 'react'
import { Link } from 'react-router'
import { TricolorEdge } from '@/components/ui/decoration/tricolor-edge'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { CompetitionPageTestIds } from '@/constants/competitionDataTestIds'
import { CompetitionSignUpTestIds } from '@/constants/registrationDataTestIds'
import { buttonVariants } from '@/lib/button-variants'
import type { CompetitionDto } from '@/types/competitions'
import { formatDate } from '@/utils/date-utils'
import { readString } from '@/utils/untrusted'
import { formatInTimeZone } from '@/utils/dublin-time'
import {
  formatEntryFee,
  registrationMessage,
  registrationZoneLabel,
} from '../utils/competition-format'
import { DivisionGroups } from './division-groups'
import { RegistrationStateBadge } from './registration-state-badge'

const { details, registration } = uiContent.competition

interface CompetitionDetailsProps {
  competition: CompetitionDto
  /** Shown after the divisions, such as the public competitor list. */
  children?: ReactNode
}

const factLabelClass =
  'text-xs font-semibold uppercase tracking-wider text-fg-subtle'
const factValueClass = 'mt-1 text-sm text-fg'

export const CompetitionDetails = function CompetitionDetails({
  competition,
  children,
}: CompetitionDetailsProps): JSX.Element {
  const venueName = readString(competition.venue?.venue)
  const venueAddress = readString(competition.venue?.address)
  const hasLimit =
    competition.competitorLimit !== null &&
    competition.competitorLimit !== undefined

  return (
    <article data-testid={CompetitionPageTestIds.ROOT}>
      <Link
        to={paths.competitions.getHref()}
        className="mb-4 inline-block rounded-sm text-sm font-semibold text-primary-700 underline-offset-2 hover:underline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus dark:text-primary-300"
        data-testid={CompetitionPageTestIds.BACK_LINK}
      >
        {`← ${details.backLink}`}
      </Link>

      <header className="relative mb-8 overflow-hidden rounded-xl bg-surface-solid px-5 py-6 ring-1 ring-hairline sm:px-7">
        <TricolorEdge />
        <div className="relative">
          <h1
            className="display-expanded text-3xl font-bold text-fg sm:text-4xl"
            data-testid={CompetitionPageTestIds.NAME}
          >
            {competition.name}
          </h1>

          <dl className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <dt className={factLabelClass}>{details.dateLabel}</dt>
              <dd
                className={factValueClass}
                data-testid={CompetitionPageTestIds.DATE}
              >
                {formatDate(competition.date)}
              </dd>
            </div>
            <div>
              <dt className={factLabelClass}>{details.venueLabel}</dt>
              <dd
                className={factValueClass}
                data-testid={CompetitionPageTestIds.VENUE}
              >
                <span className="block font-semibold">{venueName}</span>
                {venueAddress && (
                  <span className="block text-fg-muted">{venueAddress}</span>
                )}
              </dd>
            </div>
            <div>
              <dt className={factLabelClass}>{details.feeLabel}</dt>
              <dd
                className={factValueClass}
                data-testid={CompetitionPageTestIds.FEE}
              >
                <span className="font-semibold">
                  {formatEntryFee(
                    competition.entryFeeCents,
                    competition.currency
                  )}
                </span>{' '}
                <span className="text-fg-muted">{details.feeNote}</span>
              </dd>
            </div>
            <div>
              <dt className={factLabelClass}>{details.windowLabel}</dt>
              <dd
                className={factValueClass}
                data-testid={CompetitionPageTestIds.WINDOW}
              >
                {`${formatInTimeZone(competition.registrationOpensAt, competition.timeZone)} ${details.windowSeparator} ${formatInTimeZone(competition.registrationClosesAt, competition.timeZone)}`}{' '}
                <span className="text-fg-muted">{`(${registrationZoneLabel(competition.timeZone)})`}</span>
              </dd>
            </div>
            {hasLimit && (
              <div>
                <dt className={factLabelClass}>{details.placesLabel}</dt>
                <dd
                  className={factValueClass}
                  data-testid={CompetitionPageTestIds.PLACES}
                >
                  {`${competition.placesTaken} ${details.placesSeparator} ${competition.competitorLimit} ${details.placesTakenSuffix}`}
                </dd>
              </div>
            )}
          </dl>
        </div>
      </header>

      <section
        aria-labelledby="competition-registration-heading"
        className="mb-8 rounded-xl bg-surface-solid p-5 ring-1 ring-hairline sm:px-7"
        data-testid={CompetitionPageTestIds.REGISTRATION_STATUS}
      >
        <div className="flex flex-wrap items-center gap-3">
          <h2
            id="competition-registration-heading"
            className="text-lg font-bold text-fg"
          >
            {registration.heading}
          </h2>
          <RegistrationStateBadge
            status={competition.status}
            registrationState={competition.registrationState}
          />
        </div>
        <p
          className="mt-2 text-sm text-fg-muted"
          data-testid={CompetitionPageTestIds.REGISTRATION_MESSAGE}
        >
          {registrationMessage(competition)}
        </p>
        {competition.status === 'PUBLISHED' &&
          competition.registrationState === 'OPEN' && (
            <div className="mt-4 flex flex-wrap items-center gap-4">
              <Link
                to={paths.competitionSignUp.getHref(competition.slug)}
                className={buttonVariants({ size: 'lg' })}
                data-testid={CompetitionSignUpTestIds.SIGN_UP_LINK}
              >
                {uiContent.registrations.callToAction.signUp}
              </Link>
              <Link
                to={paths.accountSignUps.getHref()}
                className="text-sm font-semibold text-primary-700 underline-offset-2 hover:underline dark:text-primary-300"
                data-testid={CompetitionSignUpTestIds.MY_SIGN_UPS_LINK}
              >
                {uiContent.registrations.callToAction.mySignUps}
              </Link>
            </div>
          )}
      </section>

      {competition.description && (
        <section aria-labelledby="competition-about-heading" className="mb-8">
          <h2
            id="competition-about-heading"
            className="mb-3 text-lg font-bold text-fg"
          >
            {details.aboutHeading}
          </h2>
          <p
            className="whitespace-pre-line text-sm leading-relaxed text-fg-muted"
            data-testid={CompetitionPageTestIds.DESCRIPTION}
          >
            {competition.description}
          </p>
        </section>
      )}

      <section aria-labelledby="competition-divisions-heading">
        <h2
          id="competition-divisions-heading"
          className="mb-3 text-lg font-bold text-fg"
        >
          {details.divisionsHeading}
        </h2>
        <DivisionGroups divisions={competition.divisions} />
      </section>
      {children}
    </article>
  )
}
