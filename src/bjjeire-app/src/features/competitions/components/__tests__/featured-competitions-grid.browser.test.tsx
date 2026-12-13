import { render } from 'vitest-browser-react'
import { page } from 'vitest/browser'
import { afterEach, describe, expect, it } from 'vitest'
import { CompetitionsFeaturedTestIds } from '@/constants/competitionDataTestIds'
import { createCompetitionSummary } from '@/testing/factories/competition.factory'
import { makeFeatureFlagWrapper } from '@/testing/render-utils'
import { FeaturedCompetitions } from '../featured-competitions'

const wrapper = makeFeatureFlagWrapper({ Competitions: true })
const upcoming = Array.from({ length: 6 }, () => createCompetitionSummary())

/** How many cards share the first card's row. */
function cardsInFirstRow(): number {
  const cards = [
    ...document.querySelectorAll(
      `[data-testid="${CompetitionsFeaturedTestIds.FEATURED_CARD}"]`
    ),
  ]
  const top = cards[0].getBoundingClientRect().top
  return cards.filter(card => card.getBoundingClientRect().top === top).length
}

// #9199: a wide screen shows four cards a row (Shop uses the same grid).
describe('Featured competitions grid (browser)', () => {
  afterEach(async () => {
    await page.viewport(1280, 800)
  })

  it.each([
    [1536, 4],
    [1280, 4],
    [1024, 4],
    [768, 3],
    [640, 2],
    [390, 1],
  ])(
    'given a %ipx wide page, when six competitions are listed, then %i share a row',
    async (width, perRow) => {
      await page.viewport(width, 900)
      await render(<FeaturedCompetitions upcoming={upcoming} />, { wrapper })

      expect(cardsInFirstRow()).toBe(perRow)
      expect(document.documentElement.scrollWidth).toBeLessThanOrEqual(width)
    }
  )
})
