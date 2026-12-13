import type { CSSProperties, JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cardGridClass } from '@/lib/card-action-variants'
import { CompetitionsFeaturedTestIds } from '@/constants/competitionDataTestIds'
import type { CompetitionSummaryDto } from '@/types/competitions'
import { CompetitionCard } from './competition-card'

const { featured } = uiContent.competition

interface FeaturedCompetitionsProps {
  upcoming: CompetitionSummaryDto[]
}

/**
 * This organisation's own upcoming competitions, earliest first (#3006). The page owns
 * loading, error and the empty state (spec 006, #9006).
 */
export const FeaturedCompetitions = function FeaturedCompetitions({
  upcoming,
}: FeaturedCompetitionsProps): JSX.Element {
  return (
    <section
      className="mb-8"
      aria-labelledby="featured-competitions-heading"
      data-testid={CompetitionsFeaturedTestIds.FEATURED_SECTION}
    >
      <h2
        id="featured-competitions-heading"
        className="display-expanded text-xl font-bold text-fg"
      >
        {featured.heading}
      </h2>
      <p className="mb-4 text-sm text-fg-subtle">{featured.intro}</p>
      <ul
        className={cardGridClass}
        aria-label={featured.ariaLabel}
        data-testid={CompetitionsFeaturedTestIds.FEATURED_LIST}
      >
        {upcoming.map((competition, index) => (
          <li
            key={competition.id}
            className="animate-rise"
            style={{ '--i': index } as CSSProperties}
          >
            <CompetitionCard
              competition={competition}
              dataTestId={CompetitionsFeaturedTestIds.FEATURED_CARD}
            />
          </li>
        ))}
      </ul>
    </section>
  )
}
