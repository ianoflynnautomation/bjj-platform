import type { JSX } from 'react'
import { Link } from 'react-router'
import {
  CalendarDaysIcon,
  MapPinIcon,
  TicketIcon,
} from '@heroicons/react/20/solid'
import { Card, CardContent } from '@/components/ui/card/card'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import {
  CompetitionCardTestIds,
  CompetitionsFeaturedTestIds,
} from '@/constants/competitionDataTestIds'
import { buttonVariants } from '@/lib/button-variants'
import { cn } from '@/lib/cn'
import type { CompetitionSummaryDto } from '@/types/competitions'
import { formatDate } from '@/utils/date-utils'
import { readString } from '@/utils/untrusted'
import { formatEntryFee } from '../utils/competition-format'
import {
  COMPETITION_IMAGE,
  COMPETITION_IMAGE_HEIGHT,
  COMPETITION_IMAGE_WIDTH,
} from '../utils/card-image'
import { RegistrationStateBadge } from './registration-state-badge'

const { card } = uiContent.competition

interface CompetitionCardProps {
  competition: CompetitionSummaryDto
  dataTestId?: string
}

export const CompetitionCard = function CompetitionCard({
  competition,
  dataTestId = CompetitionsFeaturedTestIds.FEATURED_CARD,
}: CompetitionCardProps): JSX.Element {
  const headingId = `competition-card-heading-${competition.id}`
  const venueName = readString(competition.venue?.venue)
  const divisionsLabel =
    competition.divisionCount === 1
      ? card.divisionsSingular
      : card.divisionsPlural

  return (
    <Card
      className="relative isolate focus-within:ring-2 focus-within:ring-primary-500/60"
      data-testid={dataTestId}
      aria-labelledby={headingId}
    >
      <header className="h-28 w-full overflow-hidden bg-ink-50 sm:h-36 md:h-40">
        {/* The same logo on every card, and the heading names the competition. */}
        <img
          src={COMPETITION_IMAGE}
          alt=""
          width={COMPETITION_IMAGE_WIDTH}
          height={COMPETITION_IMAGE_HEIGHT}
          className="h-full w-full object-contain"
          loading="lazy"
          decoding="async"
          data-testid={CompetitionCardTestIds.IMAGE}
        />
      </header>

      <CardContent>
        <div className="mb-3 flex flex-wrap items-start justify-between gap-2">
          <h3
            id={headingId}
            className="text-base font-bold leading-snug text-fg"
            data-testid={CompetitionCardTestIds.NAME}
          >
            {competition.name}
          </h3>
          <RegistrationStateBadge
            status={competition.status}
            registrationState={competition.registrationState}
            dataTestId={CompetitionCardTestIds.STATE}
          />
        </div>

        <dl className="mb-4 space-y-1.5 text-sm text-fg-subtle">
          <div className="flex items-center gap-1.5">
            <dt className="sr-only">{card.dateLabel}</dt>
            <CalendarDaysIcon
              className="h-4 w-4 shrink-0 text-primary-500"
              aria-hidden="true"
            />
            <dd data-testid={CompetitionCardTestIds.DATE}>
              {formatDate(competition.date)}
            </dd>
          </div>
          {venueName && (
            <div className="flex items-center gap-1.5">
              <dt className="sr-only">{card.venueLabel}</dt>
              <MapPinIcon
                className="h-4 w-4 shrink-0 text-primary-500"
                aria-hidden="true"
              />
              <dd data-testid={CompetitionCardTestIds.VENUE}>{venueName}</dd>
            </div>
          )}
          <div className="flex items-center gap-1.5">
            <dt className="sr-only">{card.feeLabel}</dt>
            <TicketIcon
              className="h-4 w-4 shrink-0 text-primary-500"
              aria-hidden="true"
            />
            <dd data-testid={CompetitionCardTestIds.FEE}>
              {formatEntryFee(competition.entryFeeCents, competition.currency)}
            </dd>
          </div>
        </dl>

        <p
          className="mb-4 text-sm text-fg-muted"
          data-testid={CompetitionCardTestIds.DIVISION_COUNT}
        >
          {`${competition.divisionCount} ${divisionsLabel}`}
        </p>

        <Link
          to={paths.competition.getHref(competition.slug)}
          aria-label={`${card.viewButton}: ${competition.name}`}
          className={cn(buttonVariants({ variant: 'solid' }), 'mt-auto')}
          data-testid={CompetitionCardTestIds.LINK}
        >
          {card.viewButton}
        </Link>
      </CardContent>
    </Card>
  )
}
